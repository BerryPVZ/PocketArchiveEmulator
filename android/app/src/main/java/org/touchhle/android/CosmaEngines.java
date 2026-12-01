/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
final class CosmaEngines {
    static final String[] IDS={"berry","klug","touchhle","taphle","titanium","berryhle","applejuice","reborn","rebornexp"};
    static final String[] NAMES={"HyperHLE · BerryPVZ", "HyperHLE · KlugKlugTG", "touchHLE · Official", "tapHLE · ephun", "titaniumHLE · Gitsnup","BerryHLE · BerryPVZ","AppleJuiceHLE","HyperHLE-Reborn · KlugKlugTG","Reborn-Experimental · Zanuaimi"};
    static final String[] URLS={"https://github.com/BerryPVZ/HyperHLE-Fork","https://github.com/KlugKlugTG/HyperHLE-Fork","https://github.com/touchHLE/touchHLE","https://github.com/ephun/tapHLE","https://github.com/Gitsnup/titaniumHLE","https://github.com/BerryPVZ/BerryHLE","https://github.com/BerryPVZ/BerryHLE","https://github.com/KlugKlugTG/HyperHLE-Reborn","https://github.com/Zanuaimi/HyperHLE-Reborn-Experimental"};
    static int index(String id){for(int i=0;i<IDS.length;i++)if(IDS[i].equals(id))return i;return 0;}
    static String valid(String id){return IDS[index(id)];}
    static String library(String id){return "rebornexp".equals(id)?"touchHLE_rebornexp":"reborn".equals(id)?"touchHLE_reborn":"applejuice".equals(id)?"touchHLE_applejuice":"berryhle".equals(id)?"touchHLE_berryhle":"titanium".equals(id)?"touchHLE_titanium":"taphle".equals(id)?"touchHLE_tap":"klug".equals(id)?"touchHLE_klug":"touchhle".equals(id)?"touchHLE_upstream":"touchHLE";}
}
