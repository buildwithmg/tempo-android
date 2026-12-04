package app.tempo.tracker;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.Random;

/** Diffuse light sits behind the transparent panels in window coordinates. */
final class GlassBackdrop extends Drawable {
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
  private final Shader grain;
  private Shader[] light;

  GlassBackdrop() {
    int size = 72;
    int[] pixels = new int[size * size];
    Random random = new Random(41);
    for (int i = 0; i < pixels.length; i++)
      pixels[i] = Color.argb(random.nextInt(8), 255, 255, 255);
    Bitmap texture = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
    grain = new BitmapShader(texture, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
  }

  protected void onBoundsChange(Rect b) {
    float w = b.width(), h = b.height();
    if (w <= 0 || h <= 0) return;
    light =
        new Shader[] {
          glow(.68f * w, -.02f * h, .88f * w, 0xb962692d),
          glow(1.03f * w, .55f * h, .92f * w, 0x72606462),
          glow(-.06f * w, .85f * h, .87f * w, 0xa244624b)
        };
  }

  private Shader glow(float x, float y, float r, int c) {
    return new RadialGradient(x, y, r, c, c & 0xffffff, Shader.TileMode.CLAMP);
  }

  public void draw(Canvas c) {
    Rect b = getBounds();
    c.drawColor(0xff181a1a);
    if (light != null)
      for (Shader s : light) {
        paint.setShader(s);
        c.drawRect(b, paint);
      }
    paint.setShader(grain);
    c.drawRect(b, paint);
  }

  public void setAlpha(int alpha) {}

  public void setColorFilter(ColorFilter filter) {}

  public int getOpacity() {
    return PixelFormat.OPAQUE;
  }
}
