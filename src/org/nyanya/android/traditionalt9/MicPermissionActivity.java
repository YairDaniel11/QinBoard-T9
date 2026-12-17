package org.nyanya.android.traditionalt9;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

/** בקשת הרשאת מיקרופון להכתבה (מקלדת לא יכולה לבקש הרשאה בעצמה). חלון שקוף שנסגר מיד. */
public class MicPermissionActivity extends Activity {
	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		if (Build.VERSION.SDK_INT < 23) {
			finish();
			return;
		}
		ask();
	}

	@TargetApi(23)
	private void ask() {
		if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
			finish();
			return;
		}
		requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
	}

	@Override
	public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
		boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
		Toast.makeText(this, ok ? R.string.dictation_permission_ok : R.string.dictation_no_permission, Toast.LENGTH_LONG).show();
		finish();
	}
}
