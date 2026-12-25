package dev.thephonemod.ui;

public interface Gfx {
    int width();

    int height();

    void fill(int x1, int y1, int x2, int y2, int argb);

    void text(String s, int x, int y, int argb);

    void textScaled(String s, float x, float y, float scale, int argb);

    void image(Object tex, int x, int y, int w, int h, int u, int v, int rw, int rh, int texW, int texH);

    void stamp(Object texture, float x, float y, float w, float h, int u, int v, int regionW, int regionH, int textureW, int textureH, int argb);

    void push(float x, float y, float scale);

    void pop();

    void pushTurned(float x, float y);

    void item(Object stack, int x, int y);

    void scissor(int x1, int y1, int x2, int y2);

    void endScissor();
}
