package t.dich;
import android.app.*; import android.content.*; import android.os.*; import android.net.Uri;
import android.media.projection.MediaProjectionManager; import android.provider.Settings; import android.widget.*;
public class MainActivity extends Activity {
  EditText key, model; CheckBox dub;
  protected void onCreate(Bundle x) {
    super.onCreate(x);
    SharedPreferences p = getSharedPreferences("c", 0);
    LinearLayout l = new LinearLayout(this); l.setOrientation(1); l.setPadding(48, 96, 48, 48);
    key = new EditText(this); key.setHint("Gemini API key"); key.setInputType(129); key.setText(p.getString("key", ""));
    model = new EditText(this); model.setText(p.getString("model", "gemini-3.5-flash-lite"));
    dub = new CheckBox(this); dub.setText("Lồng tiếng Việt"); dub.setChecked(p.getBoolean("dub", false));
    Button start = new Button(this); start.setText("Bắt đầu dịch");
    Button stop = new Button(this); stop.setText("Dừng");
    l.addView(key); l.addView(model); l.addView(dub); l.addView(start); l.addView(stop); setContentView(l);
    requestPermissions(new String[]{"android.permission.RECORD_AUDIO", "android.permission.POST_NOTIFICATIONS"}, 1);
    start.setOnClickListener(v -> {
      p.edit().putString("key", key.getText().toString().trim()).putString("model", model.getText().toString().trim()).putBoolean("dub", dub.isChecked()).apply();
      if (!Settings.canDrawOverlays(this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
      else if (checkSelfPermission("android.permission.RECORD_AUDIO") != 0) Toast.makeText(this, "Hãy cấp quyền ghi âm", 1).show();
      else startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), 2);
    });
    stop.setOnClickListener(v -> stopService(new Intent(this, CaptureService.class)));
  }
  protected void onActivityResult(int q, int r, Intent d) {
    if (q == 2 && r == RESULT_OK) startForegroundService(new Intent(this, CaptureService.class).putExtra("r", r).putExtra("d", d));
  }
}
