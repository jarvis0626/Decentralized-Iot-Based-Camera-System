package com.dics.dics_backend.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MasscanParser {
    private static final Pattern DISCOVERED_PATTERN =
            Pattern.compile("Discovered open port \\d+/tcp on ([0-9]{1,3}(?:\\.[0-9]{1,3}){3})");

    public static Set<String> parseIps(String masscanOutput) {
        Set<String> ips = new LinkedHashSet<>();
        if (masscanOutput == null || masscanOutput.isBlank()) return ips;
        Matcher m = DISCOVERED_PATTERN.matcher(masscanOutput);
        while (m.find()) {
            ips.add(m.group(1));
        }
        return ips;
    }
}
