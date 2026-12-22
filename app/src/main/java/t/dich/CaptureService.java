package t.dich;
import android.app.*; import android.content.*; import android.os.*; import android.media.*; import android.media.projection.*;
import android.speech.tts.TextToSpeech; import android.view.*; import android.widget.TextView; import android.util.Base64;
import java.net.*; import java.util.*; import java.util.concurrent.*; import org.json.*;
public class CaptureService extends Service {
  volatile boolean run; AudioRecord rec; MediaProjection proj; TextView sub; TextToSpeech tts;
  final Handler ui = new Handler(Looper.getMainLooper());
  final ThreadPoolExecutor net = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(2), new ThreadPoolExecutor.DiscardOldestPolicy());
  public IBinder onBind(Intent i) { return null; }
  public int onStartCommand(Intent i, int f, int id) {
    if (i == null || run) return START_NOT_STICKY;
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("c", "Dịch", 2));
    startForeground(1, new Notification.Builder(this, "c").setContentTitle("Đang dịch âm thanh").setSmallIcon(android.R.drawable.ic_btn_speak_now).build(), 32);
    proj = getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("r", 0), i.getParcelableExtra("d"));
    proj.registerCallback(new MediaProjection.Callback() { public void onStop() { stopSelf(); } }, ui);
    sub = new TextView(this); sub.setTextColor(-1); sub.setBackgroundColor(0xAA000000); sub.setTextSize(18); sub.setGravity(17); sub.setText("Đang nghe…");
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 8 | 16, -3);
    lp.gravity = Gravity.BOTTOM; lp.y = 120; lp.alpha = 0.8f;
    getSystemService(WindowManager.class).addView(sub, lp);
    SharedPreferences p = getSharedPreferences("c", 0);
    if (p.getBoolean("dub", false)) tts = new TextToSpeech(this, s -> {
      if (s != 0 || tts.setLanguage(new Locale("vi", "VN")) < 0) show("Máy chưa có giọng đọc tiếng Việt");
      // usage này không bị thu lại, tránh app tự dịch tiếng lồng của mình
      tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).build());
    });
    AudioPlaybackCaptureConfiguration cfg = new AudioPlaybackCaptureConfiguration.Builder(proj)
      .addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
    rec = new AudioRecord.Builder().setAudioPlaybackCaptureConfig(cfg)
      .setAudioFormat(new AudioFormat.Builder().setEncoding(2).setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
      .setBufferSizeInBytes(64000).build();
    run = true; rec.startRecording();
    new Thread(() -> {
      short[] b = new short[1600]; Segmenter seg = new Segmenter();
      while (run) {
        int n = rec.read(b, 0, b.length); if (n <= 0) continue;
        byte[] w = seg.feed(b, n);
        if (w != null && run) net.execute(() -> translate(w, p.getString("key", ""), p.getString("model", "")));
      }
      rec.release();
    }).start();
    return START_NOT_STICKY;
  }
  void show(String s) { ui.post(() -> { if (run) sub.setText(s); }); }
  void translate(byte[] wav, String key, String model) {
    try {
      JSONObject audio = new JSONObject().put("inline_data", new JSONObject().put("mime_type", "audio/wav").put("data", Base64.encodeToString(wav, Base64.NO_WRAP)));
      JSONObject ask = new JSONObject().put("text", "Translate the English or Japanese speech into natural Vietnamese. Output only the translation. If there is no speech, output nothing.");
      JSONObject body = new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(ask).put(audio))));
      HttpURLConnection c = (HttpURLConnection) new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection();
      c.setConnectTimeout(8000); c.setReadTimeout(15000); c.setDoOutput(true);
      c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key);
      c.getOutputStream().write(body.toString().getBytes("UTF-8"));
      if (c.getResponseCode() != 200) { show("Lỗi dịch: mã " + c.getResponseCode()); return; }
      String raw = new Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A").next();
      JSONArray parts = new JSONObject(raw).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").optJSONArray("parts");
      String t = parts == null ? "" : parts.getJSONObject(0).optString("text").trim();
      if (t.isEmpty() || !run) return;
      show(t); if (tts != null) tts.speak(t, TextToSpeech.QUEUE_ADD, null, "s");
    } catch (Exception e) { show("Lỗi: " + e.getClass().getSimpleName()); }
  }
  public void onDestroy() {
    run = false; net.shutdownNow();
    if (rec != null) rec.stop();
    if (proj != null) proj.stop();
    if (tts != null) tts.shutdown();
    if (sub != null) getSystemService(WindowManager.class).removeView(sub);
  }
}
