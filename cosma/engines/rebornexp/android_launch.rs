/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
//! Decode SDL's Android entry-point arguments before entering the emulator.

use std::ffi::{c_char, c_int, CStr};

/// Copy SDL's C argv, preserving argv[0] for the normal command-line parser.
///
/// # Safety
/// For a positive argc, argv must point to argc readable pointers, and each
/// non-null pointer must refer to a readable, NUL-terminated C string. SDL
/// guarantees these buffers remain alive until SDL_main returns.
pub(crate) unsafe fn arguments(
    argc: c_int,
    argv: *const *const c_char,
) -> Result<Vec<String>, String> {
    if argc < 0 {
        return Err("SDL supplied a negative argument count".into());
    }
    if argc == 0 {
        // The regular parser always consumes argv[0], even for the menu.
        return Ok(vec!["Cosma".into()]);
    }
    if argv.is_null() {
        return Err("SDL supplied a null argument vector".into());
    }
    let pointers = unsafe { std::slice::from_raw_parts(argv, argc as usize) };
    pointers
        .iter()
        .enumerate()
        .map(|(index, &pointer)| {
            if pointer.is_null() {
                return Err(format!("SDL argument {index} is null"));
            }
            unsafe { CStr::from_ptr(pointer) }
                .to_str()
                .map(str::to_owned)
                .map_err(|_| format!("SDL argument {index} is not valid UTF-8"))
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::ffi::CString;

    fn decode(values: &[&str]) -> Vec<String> {
        let strings: Vec<_> = values.iter().map(|s| CString::new(*s).unwrap()).collect();
        let pointers: Vec<_> = strings.iter().map(|s| s.as_ptr()).collect();
        unsafe { arguments(pointers.len() as c_int, pointers.as_ptr()) }.unwrap()
    }

    #[test]
    fn selected_ipa_reaches_parser_after_program_name() {
        let path = "/storage/emulated/0/Android/data/org.cosma.emulator/files/touchHLE_apps/Rescue Roby.ipa";
        let mut args = decode(&["app_process", path]).into_iter();
        assert_eq!(args.next().as_deref(), Some("app_process"));
        // main consumes argv[0]; the selected path must remain after it.
        assert_eq!(args.next().as_deref(), Some(path));
        assert_eq!(args.next(), None);
    }

    #[test]
    fn explicit_menu_has_no_app_argument() {
        assert_eq!(decode(&["app_process"]), ["app_process"]);
        let args = unsafe { arguments(0, std::ptr::null()) }.unwrap();
        assert_eq!(args.len(), 1);
    }

    #[test]
    fn spaces_unicode_and_options_are_preserved() {
        let values = ["app_process", "/apps/Café 植物.ipa", "--info"];
        assert_eq!(decode(&values), values);
    }

    #[test]
    fn invalid_vectors_fail_instead_of_opening_menu() {
        assert!(unsafe { arguments(-1, std::ptr::null()) }.is_err());
        assert!(unsafe { arguments(1, std::ptr::null()) }.is_err());
        let pointers = [std::ptr::null()];
        assert!(unsafe { arguments(1, pointers.as_ptr()) }.is_err());
        let invalid = [0xffu8, 0];
        let pointers = [invalid.as_ptr().cast()];
        assert!(unsafe { arguments(1, pointers.as_ptr()) }.is_err());
    }
}
