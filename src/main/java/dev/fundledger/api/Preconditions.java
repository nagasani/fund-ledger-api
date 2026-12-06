package dev.fundledger.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Preconditions {
    private static final Pattern VERSION = Pattern.compile("\"([1-9][0-9]{0,18})\"");

    private Preconditions() {
    }

    public static long version(String ifMatch) {
        if (ifMatch == null) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "Supply the resource ETag in If-Match.");
        }
        Matcher matcher = VERSION.matcher(ifMatch.strip());
        if (matcher.matches()) {
            try {
                return Long.parseLong(matcher.group(1));
            } catch (NumberFormatException ignored) {
                // The supplied token exceeds the supported version range.
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "If-Match must contain one quoted positive version.");
    }

    public static ResponseStatusException staleVersion() {
        return new ResponseStatusException(HttpStatus.PRECONDITION_FAILED, "The resource has changed. Read it again.");
    }

    public static String etag(long version) {
        return "\"" + version + "\"";
    }
}
