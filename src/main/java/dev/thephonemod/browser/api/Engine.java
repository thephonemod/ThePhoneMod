package dev.thephonemod.browser.api;

import java.io.File;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public interface Engine {
    void start(File dir, File cache, Consumer<String> log) throws Exception;

    void stop() throws InterruptedException;

    Page open(String url, String referrer, int w, int hgt, FrameSink frms);

    Tab tab(int width, int height, double scale, boolean secret, FrameSink frms, Events events);

    void forgetSecrets();

    String debug();

    interface FrameSink {
        void frame(int[] argb, int w, int hgt);
    }

    interface Page {
        void click(int x, int y);

        void script(String js);

        String report();

        String title();

        String url();

        void navigate(String url, String referrer);

        void close();

        default void back() {
        }

        default void forward() {
        }

        default void reload() {
        }

        default void stopLoading() {
        }

        default boolean canGoBack() {
            return false;
        }

        default boolean canGoForward() {
            return false;
        }

        default boolean loading() {
            return false;
        }

        default String loadError() {
            return null;
        }

        default String address() {
            return null;
        }

        default void resize(int w, int h) {
        }

        default void focus(boolean on) {
        }

        default void repaint() {
        }

        default void hidden(boolean hidden) {
        }

        default void preload(String js) {
        }

        default void zoom(double lvl) {
        }

        default void press(int x, int y) {
        }

        default void drag(int x, int y) {
        }

        default void release(int x, int y) {
        }
    }

    interface Tab extends Page {
        void view(int width, int h, double scale);

        void call(String method, String args, Consumer<String> then);

        boolean menuAt(int x, int y);
    }

    interface Events {
        void ready();

        void message(String str);

        void started(String url);

        void address(String url);

        void popup(String url, boolean asked);

        void dialog(int kind, String from, String msg, String preset, BiConsumer<Boolean, String> ans);

        void dialogGone();

        void fullscreen(boolean on);

        void download(String url, String name, String typ, long sz, Consumer<String> resp);

        void downloading(int id, String url, String where, long done, long sz, int st);

        void files(boolean many, List<String> kinds, Consumer<List<String>> answer);

        void signIn(String host, String realm, BiConsumer<String, String> resp);

        void crashed();
    }

    int DOWNLOAD_RUNNING = 0;
    int DOWNLOAD_DONE = 1;
    int DOWNLOAD_STOPPED = 2;
}
