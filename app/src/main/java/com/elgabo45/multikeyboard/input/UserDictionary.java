package com.elgabo45.multikeyboard.input;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small SQLite-backed personal dictionary. */
public class UserDictionary extends SQLiteOpenHelper {

    private static final String DB_NAME = "multikeyboard.db";
    private static final int DB_VERSION = 2;
    private static final String TABLE = "words";
    private static final String BIGRAM_TABLE = "bigrams";

    public UserDictionary(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createTables(db);
    }

    private void createTables(SQLiteDatabase db) {
        db.execSQL(
                "CREATE TABLE IF NOT EXISTS "
                        + TABLE
                        + " ("
                        + "word TEXT NOT NULL, "
                        + "lang TEXT NOT NULL, "
                        + "freq INTEGER NOT NULL DEFAULT 1, "
                        + "updated INTEGER NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (word, lang))");
        db.execSQL(
                "CREATE TABLE IF NOT EXISTS "
                        + BIGRAM_TABLE
                        + " ("
                        + "prev TEXT NOT NULL, "
                        + "next TEXT NOT NULL, "
                        + "lang TEXT NOT NULL, "
                        + "freq INTEGER NOT NULL DEFAULT 1, "
                        + "updated INTEGER NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (prev, next, lang))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        createTables(db);
    }

    public void learn(String lang, String word) {
        if (word == null || word.length() < 2 || word.length() > 40) {
            return;
        }
        String clean = word.toLowerCase(Locale.ROOT);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL(
                    "INSERT OR IGNORE INTO "
                            + TABLE
                            + " (word, lang, freq, updated) VALUES (?, ?, 1, ?)",
                    new Object[] {clean, lang, System.currentTimeMillis()});
            db.execSQL(
                    "UPDATE "
                            + TABLE
                            + " SET freq = freq + 1, updated = ?"
                            + " WHERE word = ? AND lang = ?",
                    new Object[] {System.currentTimeMillis(), clean, lang});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void addWords(String lang, List<String> words) {
        if (words == null || words.isEmpty()) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            for (String word : words) {
                if (word == null) {
                    continue;
                }
                String clean = word.trim().toLowerCase(Locale.ROOT);
                if (clean.length() < 1 || clean.length() > 40) {
                    continue;
                }
                values.clear();
                values.put("word", clean);
                values.put("lang", lang);
                values.put("freq", 1);
                values.put("updated", System.currentTimeMillis());
                db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<String> getWords(String lang) {
        List<String> result = new ArrayList<String>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor =
                    db.query(
                            TABLE,
                            new String[] {"word"},
                            "lang = ?",
                            new String[] {lang},
                            null,
                            null,
                            "freq DESC, updated DESC",
                            "5000");
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0));
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return result;
    }

    public int count(String lang) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor =
                    db.rawQuery(
                            "SELECT COUNT(*) FROM " + TABLE + " WHERE lang = ?",
                            new String[] {lang});
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return 0;
    }

    public void learnBigram(String lang, String previous, String next) {
        if (previous == null || next == null) {
            return;
        }
        String prev = previous.trim().toLowerCase(Locale.ROOT);
        String word = next.trim().toLowerCase(Locale.ROOT);
        if (prev.length() < 1 || prev.length() > 40 || word.length() < 1 || word.length() > 40) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL(
                    "INSERT OR IGNORE INTO "
                            + BIGRAM_TABLE
                            + " (prev, next, lang, freq, updated) VALUES (?, ?, ?, 1, ?)",
                    new Object[] {prev, word, lang, System.currentTimeMillis()});
            db.execSQL(
                    "UPDATE "
                            + BIGRAM_TABLE
                            + " SET freq = freq + 1, updated = ?"
                            + " WHERE prev = ? AND next = ? AND lang = ?",
                    new Object[] {System.currentTimeMillis(), prev, word, lang});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<String> getBigrams(String lang, String previous, int limit) {
        List<String> result = new ArrayList<String>();
        if (previous == null || previous.length() == 0) {
            return result;
        }
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = null;
        try {
            cursor =
                    db.query(
                            BIGRAM_TABLE,
                            new String[] {"next"},
                            "lang = ? AND prev = ?",
                            new String[] {lang, previous.toLowerCase(Locale.ROOT)},
                            null,
                            null,
                            "freq DESC, updated DESC",
                            String.valueOf(Math.max(1, limit)));
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0));
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return result;
    }

    public void clear() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE, null, null);
        db.delete(BIGRAM_TABLE, null, null);
    }
}
