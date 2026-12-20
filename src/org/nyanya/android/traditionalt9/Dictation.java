package org.nyanya.android.traditionalt9;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognitionListener;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.inputmethod.InputConnection;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * הכתבה בלחיצה ארוכה על 0 (במצבי טקסט). משתמש בשירות זיהוי הדיבור של "עוזר אישי" אם הוא מותקן
 * (il.ozerishi, עובד בלי אינטרנט), ואחרת בשירות ברירת המחדל של המכשיר.
 * הטקסט החלקי מוצג כטקסט בעריכה (composing), והסופי נכתב לשדה. לחיצה ארוכה נוספת עוצרת.
 */
final class Dictation implements RecognitionListener {
	private static final String OZER_PKG = "il.ozerishi";

	private final InputMethodService ime;
	private SpeechRecognizer sr;
	private boolean listening;
	/** ההקשבה הנוכחית עוברת דרך העוזר (ולא דרך שירות המכשיר). */
	private boolean viaOzer;
	/** הטקסט החלקי האחרון שהגיע (מוצג בשדה כטקסט בעריכה). */
	private String lastPartial = "";
	/** מה שנאמר עד הלחיצה הראשונה על מקש בזמן ההקשבה; null = לא נלחץ מקש. */
	private String atKey;
	/** "שירות עסוק" מהעוזר: עוד כמה ניסיונות שקטים לפני שמודיעים. */
	private int busyRetries;
	private static final int BUSY_RETRIES = 5;
	private static final long BUSY_RETRY_MS = 800;
	private final Handler handler = new Handler();
	private final Runnable retry = new Runnable() {
		@Override public void run() {
			if (listening) begin(false);
		}
	};
	/** ביטוי שהמודל "שומע" בנקישה על מקש (בלי דיבור). */
	private static final String PHANTOM = "(תודה|תודה רבה|תודה רבה לכם|תודה רבה לך)";

	Dictation(InputMethodService ime) {
		this.ime = ime;
	}

	boolean isListening() {
		return listening;
	}

	/** לחיצה ארוכה על 0: מתחיל, או עוצר אם כבר מקשיב. */
	void toggle() {
		if (listening) {
			if (sr != null) sr.stopListening();
			else cancel(); // באמצע המתנה לשירות עסוק
			return;
		}
		if (Build.VERSION.SDK_INT >= 23
				&& ime.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
			Intent i = new Intent(ime, MicPermissionActivity.class);
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			try {
				ime.startActivity(i);
			} catch (Exception e) {
				toast(R.string.dictation_no_permission);
			}
			return;
		}
		if (service() == null && !SpeechRecognizer.isRecognitionAvailable(ime)) {
			toast(R.string.dictation_no_service);
			return;
		}
		busyRetries = BUSY_RETRIES;
		lastPartial = "";
		atKey = null;
		begin(true);
	}

	private void begin(boolean announce) {
		ComponentName svc = service();
		try {
			release();
			viaOzer = svc != null;
			sr = svc != null ? SpeechRecognizer.createSpeechRecognizer(ime, svc) : SpeechRecognizer.createSpeechRecognizer(ime);
			sr.setRecognitionListener(this);
			Intent in = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
			in.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
			in.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "he-IL");
			in.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
			in.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ime.getPackageName());
			listening = true;
			sr.startListening(in);
			if (announce) toast(R.string.dictation_listening);
		} catch (Exception e) {
			listening = false;
			release();
			toast(R.string.dictation_failed);
		}
	}

	/**
	 * נלחץ מקש בזמן ההקשבה: עוצרים, והטקסט נכתב לשדה. הנקישה עצמה נקלטת במיקרופון, ולכן שומרים
	 * מה כבר נאמר עד עכשיו - "תודה רבה" שמופיע רק אחריה הוא רעש של המקש ולא דיבור.
	 */
	void keyPressed() {
		if (!listening) return;
		if (atKey == null) atKey = lastPartial;
		handler.removeCallbacks(retry);
		if (sr != null) sr.stopListening();
		else cancel(); // באמצע המתנה לשירות עסוק
	}

	/** השדה נסגר או המקלדת יוצאת: מבטלים בלי לכתוב. */
	void cancel() {
		handler.removeCallbacks(retry);
		if (!listening && sr == null) return;
		listening = false;
		InputConnection ic = ime.getCurrentInputConnection();
		if (ic != null) ic.finishComposingText();
		release();
	}

	private void release() {
		if (sr != null) {
			try {
				sr.cancel();
				sr.destroy();
			} catch (Exception ignored) {
			}
			sr = null;
		}
	}

	/** שירות הזיהוי של העוזר, אם הוא מותקן. */
	private ComponentName service() {
		try {
			List<ResolveInfo> l = ime.getPackageManager().queryIntentServices(
					new Intent(RecognitionService.SERVICE_INTERFACE), 0);
			if (l != null) {
				for (ResolveInfo r : l) {
					if (r.serviceInfo != null && OZER_PKG.equals(r.serviceInfo.packageName)) {
						return new ComponentName(r.serviceInfo.packageName, r.serviceInfo.name);
					}
				}
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	private void toast(int res) {
		Toast.makeText(ime, res, Toast.LENGTH_SHORT).show();
	}

	private static String first(Bundle b) {
		if (b == null) return null;
		ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
		return r == null || r.isEmpty() ? null : r.get(0);
	}

	/** רווח לפני הטקסט אם יש לפניו אות (לא רווח ולא תחילת שדה). */
	private String spaced(String t) {
		InputConnection ic = ime.getCurrentInputConnection();
		if (ic == null) return t;
		CharSequence before = ic.getTextBeforeCursor(1, 0);
		if (before != null && before.length() > 0 && !Character.isWhitespace(before.charAt(0))) return " " + t;
		return t;
	}

	@Override public void onPartialResults(Bundle b) {
		String t = first(b);
		InputConnection ic = ime.getCurrentInputConnection();
		if (!listening || t == null || t.length() == 0 || ic == null) return;
		lastPartial = t;
		ic.setComposingText(t, 1);
	}

	/** מוריד "תודה רבה" בסוף הטקסט, אם הוא הופיע רק אחרי לחיצה על מקש (נקישה ולא דיבור). */
	static String dropKeyPhantom(String t, String atKey) {
		if (t == null || atKey == null) return t;
		String tail = "(^|\\s)" + PHANTOM + "[.!?,]*\\s*$";
		String before = atKey.trim();
		if (before.replaceAll("[.!?,]+$", "").matches("(.*\\s)?" + PHANTOM)) return t; // נאמר באמת לפני המקש
		return t.replaceAll(tail, "").trim();
	}

	@Override public void onResults(Bundle b) {
		String t = dropKeyPhantom(first(b), atKey);
		InputConnection ic = ime.getCurrentInputConnection();
		boolean was = listening;
		listening = false;
		if (ic != null) {
			if (was && t != null && t.trim().length() > 0) {
				ic.setComposingText("", 1);
				ic.commitText(spaced(t.trim()), 1);
			} else {
				ic.finishComposingText();
			}
		}
		release();
	}

	@Override public void onError(int error) {
		boolean was = listening;
		if (was && error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY && viaOzer && busyRetries > 0 && atKey == null) {
			// העוזר עוד מסיים בקשה קודמת (או מקשיב במסך שלו): מנסים שוב בשקט עוד רגע
			busyRetries--;
			release();
			handler.postDelayed(retry, BUSY_RETRY_MS);
			return;
		}
		listening = false;
		InputConnection ic = ime.getCurrentInputConnection();
		if (ic != null) ic.finishComposingText();
		release();
		if (!was) return;
		switch (error) {
			case SpeechRecognizer.ERROR_NO_MATCH:
			case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
				toast(R.string.dictation_nothing);
				break;
			case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
				toast(viaOzer ? R.string.dictation_busy_ozer : R.string.dictation_busy);
				break;
			case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
				toast(R.string.dictation_no_permission);
				break;
			case SpeechRecognizer.ERROR_SERVER:
				// העוזר מחזיר את זה כשמודל ההכתבה לא מותקן אצלו (הגרסה הקלה של העוזר)
				toast(viaOzer ? R.string.dictation_no_model : R.string.dictation_failed);
				break;
			default:
				toast(R.string.dictation_failed);
		}
	}

	@Override public void onReadyForSpeech(Bundle params) {}
	@Override public void onBeginningOfSpeech() {}
	@Override public void onRmsChanged(float rmsdB) {}
	@Override public void onBufferReceived(byte[] buffer) {}
	@Override public void onEndOfSpeech() {}
	@Override public void onEvent(int eventType, Bundle params) {}
}
