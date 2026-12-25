package dev.thephonemod.browser.api;

import java.io.File;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public interface Engine {
    void start(File dir, File cache, Consumer<String> log) throws Exception;

    // Waits until it has closed, or a few seconds
    void stop() throws InterruptedException;

    Page open(String url, String referrer, int width, int height, FrameSink frames);

    Tab tab(int width, int height, double scale, boolean secret, FrameSink frames, Events events);

    void forgetSecrets();

    String debug();

    interface FrameSink {
        // The array is used again for the next picture
        void frame(int[] argb, int width, int height);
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

        default void resize(int width, int height) {
        }

        default void focus(boolean on) {
        }

        default void repaint() {
        }

        default void hidden(boolean hidden) {
        }

        default void preload(String js) {
        }

        default void zoom(double level) {
        }

        default void press(int x, int y) {
        }

        default void drag(int x, int y) {
        }

        default void release(int x, int y) {
        }
    }

    interface Tab extends Page {
        void view(int width, int height, double scale);

        void call(String method, String params, Consumer<String> then);

        boolean menuAt(int x, int y);
    }

    interface Events {
        void ready();

        void message(String text);

        void started(String url);

        void address(String url);

        void popup(String url, boolean asked);

        // kind: 0 a message, 1 a yes or no question, 2 a question with an answer to type
        void dialog(int kind, String from, String message, String preset, BiConsumer<Boolean, String> answer);

        void dialogGone();

        void fullscreen(boolean on);

        void download(String url, String name, String type, long size, Consumer<String> answer);

        void downloading(int id, String url, String path, long done, long size, int state);

        void files(boolean many, List<String> kinds, Consumer<List<String>> answer);

        void signIn(String host, String realm, BiConsumer<String, String> answer);

        void crashed();
    }

    int DOWNLOAD_RUNNING = 0;
    int DOWNLOAD_DONE = 1;
    int DOWNLOAD_STOPPED = 2;
}
