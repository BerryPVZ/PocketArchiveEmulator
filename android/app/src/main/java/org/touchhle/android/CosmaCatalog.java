/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

final class CosmaCatalog implements Closeable {
    static final class App {
        long id, size, icon; int os, platform;
        String title, bundle, version, url;
    }
    private final SQLiteDatabase db;
    final String revision;
    CosmaCatalog(Context context) throws IOException {
        Properties p=new Properties();
        try(InputStream in=context.getAssets().open("cosma/catalog.properties")){p.load(in);}
        revision=p.getProperty("commit","unknown");
        String sha=p.getProperty("sha256","");
        if(!sha.matches("[0-9a-f]{64}"))throw new IOException("Invalid bundled catalog fingerprint");
        File file=PocketCatalogInstall.install(context.getFilesDir(),sha,()->context.getAssets().open("cosma/catalog.db"));
        db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
    }
    List<App> search(String query, int os, boolean favoritesOnly, Set<String> favorites, int offset, int device, int sort, int maxMb) {
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        for (String word : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (word.isEmpty()) continue;
            where.append(" AND instr(search, ?) > 0"); args.add(word);
        }
        if (os != 0) { where.append(" AND min_os>=? AND min_os<?"); args.add(""+(os*10000)); args.add(""+((os+1)*10000)); }
        if(device==2||device==4){where.append(" AND (platform & ?) != 0");args.add(""+device);}
        if(maxMb>0){where.append(" AND size_kb>0 AND size_kb<=?");args.add(""+(maxMb*1024));}
        String order=sort==1?"size_kb ASC,title COLLATE NOCASE,id":sort==2?"size_kb DESC,title COLLATE NOCASE,id":"title COLLATE NOCASE,id";
        if (favoritesOnly) {
            // IDs come from our own preferences, but still bind every value.
            if (favorites.isEmpty()) return new ArrayList<>();
            where.append(" AND id IN (");
            int i=0; for (String id : favorites) { if(i++>0) where.append(','); where.append('?'); args.add(id); }
            where.append(')');
        }
        List<App> result = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id,platform,min_os,title,bundle,version,url,size_kb,icon_id FROM apps WHERE " + where + " ORDER BY "+order+" LIMIT 61 OFFSET " + Math.max(0,offset), args.toArray(new String[0]))) {
            while(c.moveToNext()) {
                App a=new App(); a.id=c.getLong(0); a.platform=c.getInt(1); a.os=c.getInt(2);
                a.title=c.getString(3); a.bundle=c.getString(4); a.version=c.getString(5);
                a.url=c.getString(6); a.size=c.getLong(7); a.icon=c.getLong(8); result.add(a);
            }
        }
        return result;
    }
    int count() { try(Cursor c=db.rawQuery("SELECT value FROM metadata WHERE key='count'",null)) { return c.moveToFirst()?c.getInt(0):0; } }
    static String os(int n) { return n==0?"Unknown":(n/10000)+"."+(n/100%100)+(n%100==0?"":"."+(n%100)); }
    public void close() { db.close(); }
}
