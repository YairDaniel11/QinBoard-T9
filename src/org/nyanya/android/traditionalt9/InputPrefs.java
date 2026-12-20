package org.nyanya.android.traditionalt9;

import android.content.Context;

/** Small UI/input preferences kept in SharedPreferences (no database upgrade needed). */
public final class InputPrefs {
	private static final String PREFS = "ui_prefs";
	private static final String KEY_STAR_DOUBLE = "star_double_press";
	private static final String KEY_SYMBOLS = "symbols_key";

	/** how the special characters window opens */
	public static final int SYMBOLS_STAR_LONG = 0; // default: long press '*' = icons, single '*' = case
	public static final int SYMBOLS_STAR_DOUBLE = 1; // double press '*' (long press disabled)
	public static final int SYMBOLS_ONE_LONG = 2; // long press '1' in text modes (some phones miss the double press)

	private InputPrefs() { }

	/** true: double press on '*' opens the special characters window (and long press is disabled). */
	public static boolean isStarDouble(Context context) {
		return getSymbolsKey(context) == SYMBOLS_STAR_DOUBLE;
	}

	/** true: long press on '1' (in text modes) opens the special characters window. */
	public static boolean isOneLongSymbols(Context context) {
		return getSymbolsKey(context) == SYMBOLS_ONE_LONG;
	}

	private static final String KEY_DICTATION = "dictation_key";

	/** what starts dictation in text modes */
	public static final int DICT_HOLD_0 = 0; // default: long press 0 types 0, holding on (about 2 s) dictates
	public static final int DICT_LONG_0 = 1; // long press 0 dictates (no digit 0)
	public static final int DICT_LONG_OK = 2; // long press on OK (center)
	public static final int DICT_LONG_POUND = 3; // long press on # (instead of a new line)
	public static final int DICT_OFF = 4;

	public static int getDictationKey(Context context) {
		try {
			return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_DICTATION, DICT_HOLD_0);
		} catch (Exception e) {
			return DICT_HOLD_0;
		}
	}

	public static void setDictationKey(Context context, int value) {
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_DICTATION, value).apply();
	}

	public static int getSymbolsKey(Context context) {
		try {
			android.content.SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
			if (p.contains(KEY_SYMBOLS)) {
				return p.getInt(KEY_SYMBOLS, SYMBOLS_STAR_LONG);
			}
			// older versions kept only the double press switch
			return p.getBoolean(KEY_STAR_DOUBLE, false) ? SYMBOLS_STAR_DOUBLE : SYMBOLS_STAR_LONG;
		} catch (Exception e) {
			return SYMBOLS_STAR_LONG;
		}
	}

	public static void setSymbolsKey(Context context, int value) {
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
				.putInt(KEY_SYMBOLS, value)
				.putBoolean(KEY_STAR_DOUBLE, value == SYMBOLS_STAR_DOUBLE)
				.apply();
	}
}
