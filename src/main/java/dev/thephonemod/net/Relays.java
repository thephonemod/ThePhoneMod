package dev.thephonemod.net;

import dev.thephonemod.proto.Proto;
import java.util.List;

public final class Relays {
    public static final String DEFAULT = "ash-4.vipservers.host:25584";
    static final String KEY = "302a300506032b65700321003a0d67e8fa79c7f9d6595eb5ebc457f0584de7a5903ecfc5a7e72fb758398da0";
    // Default until 1.1.0
    public static final String BEFORE = "216.230.234.90:25590";

    private Relays() {
    }

    static byte[] keyOf(String name) {
        if (name.equals(DEFAULT) && !KEY.isEmpty()) {
            return Proto.Secure.unhex(KEY);
        } else {
            return name.equals(BEFORE) ? Proto.Secure.unhex(Proto.COSMETICS_KEY) : null;
        }
    }

    static List<byte[]> issuers() {
        byte[] before = Proto.Secure.unhex(Proto.COSMETICS_KEY);
        return KEY.isEmpty() ? List.of(before) : List.of(Proto.Secure.unhex(KEY), before);
    }
}
