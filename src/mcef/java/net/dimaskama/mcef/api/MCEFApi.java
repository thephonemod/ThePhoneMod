package net.dimaskama.mcef.api;

import java.util.concurrent.CompletableFuture;

public interface MCEFApi {
    static Initialization initialize() {
        throw new UnsupportedOperationException();
    }

    static MCEFApi getInstance() {
        throw new UnsupportedOperationException();
    }

    MCEFBrowser createBrowser(String url, boolean transparent);

    interface Initialization {
        boolean isDone();

        float getPercentage();

        CompletableFuture<?> getFuture();
    }
}
