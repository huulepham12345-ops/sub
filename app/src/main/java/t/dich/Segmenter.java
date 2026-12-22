package t.dich;
import java.io.*; import java.nio.*;
/** Cắt luồng PCM 16kHz mono thành từng câu (theo khoảng lặng, tối đa 6s). Nhận khối 100ms. */
public class Segmenter {
  private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
  private int quiet, voiced;
  public byte[] feed(short[] s, int n) {
    double e = 0; for (int i = 0; i < n; i++) e += (double) s[i] * s[i];
    boolean loud = n > 0 && Math.sqrt(e / n) > 250;
    if (!loud && voiced == 0) return null;
    ByteBuffer b = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN);
    for (int i = 0; i < n; i++) b.putShort(s[i]);
    buf.write(b.array(), 0, n * 2);
    if (loud) { voiced++; quiet = 0; } else quiet++;
    boolean end = quiet >= 5, full = buf.size() >= 16000 * 2 * 6;
    if (!end && !full) return null;
    byte[] out = voiced >= 3 ? wav(buf.toByteArray()) : null;
    buf.reset(); quiet = voiced = 0;
    return out;
  }
  static byte[] wav(byte[] p) {
    ByteBuffer b = ByteBuffer.allocate(44 + p.length).order(ByteOrder.LITTLE_ENDIAN);
    b.put("RIFF".getBytes()).putInt(36 + p.length).put("WAVEfmt ".getBytes()).putInt(16)
     .putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16)
     .put("data".getBytes()).putInt(p.length).put(p);
    return b.array();
  }
}
