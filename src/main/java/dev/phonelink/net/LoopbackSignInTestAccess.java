package dev.phonelink.net;

public final class LoopbackSignInTestAccess {
    private LoopbackSignInTestAccess() {
    }

    public static String challenge(String verifier) {
        return LoopbackSignIn.challenge(verifier);
    }
}
