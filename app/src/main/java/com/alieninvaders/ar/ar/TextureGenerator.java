package com.alieninvaders.ar.ar;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES30;
import android.opengl.GLUtils;

import java.io.IOException;
import java.io.InputStream;

/**
 * Loads PNG textures from app assets into OpenGL ES 3.0 2D textures.
 */
public final class TextureGenerator {

    private TextureGenerator() {
    }

    public static int loadTextureFromAsset(Context context, String assetPath) {
        int[] texIds = new int[1];
        GLES30.glGenTextures(1, texIds, 0);
        int textureId = texIds[0];
        if (textureId == 0) {
            return 0;
        }

        Bitmap bitmap = null;
        try (InputStream is = context.getAssets().open(assetPath)) {
            bitmap = BitmapFactory.decodeStream(is);
        } catch (IOException e) {
            bitmap = null;
        }

        if (bitmap == null) {
            bitmap = createFallbackGridBitmap();
        }

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(
                GLES30.GL_TEXTURE_2D,
                GLES30.GL_TEXTURE_MIN_FILTER,
                GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);

        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0);
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        bitmap.recycle();
        return textureId;
    }

    private static Bitmap createFallbackGridBitmap() {
        int size = 64;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean border = (x < 3 || y < 3);
                bmp.setPixel(x, y, border ? 0xCC00F0FF : 0x22006088);
            }
        }
        return bmp;
    }
}
