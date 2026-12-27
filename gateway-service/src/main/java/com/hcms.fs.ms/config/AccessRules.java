package com.hcms.fs.ms.config;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.PathContainer.PathSegment;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.List;
import java.util.Set;

/**
 * What each role may call on the services that do not check this themselves. The payment, pharmacy, ai,
 * rag and data services have their own rules.
 */
@Component
public class AccessRules {

    private static final String ADMIN = "ROLE_ADMIN";
    private static final String DOCTOR = "ROLE_DOCTOR";
    private static final String PATIENT = "ROLE_PATIENT";

    private record Rule(HttpMethod method, PathPattern path, Set<String> roles) {
    }

    private static final PathPattern PATIENT_BY_EMAIL = pattern("/api/v1/patient/email/{email}");

    private static final List<Rule> RULES = List.of(
            rule(HttpMethod.GET, "/api/v1/patient/all", ADMIN),
            rule(HttpMethod.POST, "/api/v1/patient/**", ADMIN, PATIENT),
            rule(HttpMethod.PATCH, "/api/v1/patient/**", ADMIN, PATIENT),
            rule(HttpMethod.DELETE, "/api/v1/patient/**", ADMIN),
            rule(HttpMethod.POST, "/api/v1/doctor/**", ADMIN),
            rule(HttpMethod.DELETE, "/api/v1/doctor/**", ADMIN),
            rule(HttpMethod.PUT, "/api/v1/doctor/**", ADMIN, DOCTOR),
            rule(HttpMethod.GET, "/api/v1/appointments/all", ADMIN),
            rule(HttpMethod.POST, "/api/v1/appointments/patient/**", ADMIN),
            rule(HttpMethod.GET, "/api/v1/appointments/doctor/**", ADMIN, DOCTOR));

    public boolean allows(HttpMethod method, PathContainer path, String role, String email) {
        if (!isPlain(path)) {
            return false;
        }
        // Spring answers HEAD with the GET endpoint.
        HttpMethod effective = HttpMethod.HEAD.equals(method) ? HttpMethod.GET : method;
        var byEmail = PATIENT_BY_EMAIL.matchAndExtract(path);
        if (byEmail != null && !ADMIN.equals(role)
                && !byEmail.getUriVariables().get("email").equalsIgnoreCase(email)) {
            return false;
        }
        return RULES.stream()
                .filter(rule -> rule.method().equals(effective) && rule.path().matches(path))
                .allMatch(rule -> rule.roles().contains(role));
    }

    /** Refuses paths such as /patient//all, which a service would read as /patient/all. */
    private static boolean isPlain(PathContainer path) {
        boolean afterSeparator = false;
        for (PathContainer.Element element : path.elements()) {
            if (element instanceof PathSegment segment) {
                String text = segment.valueToMatch();
                if (text.equals(".") || text.equals("..") || text.contains("/") || text.contains("\\")) {
                    return false;
                }
                afterSeparator = false;
            } else if (afterSeparator) {
                return false;
            } else {
                afterSeparator = true;
            }
        }
        return true;
    }

    private static Rule rule(HttpMethod method, String path, String... roles) {
        return new Rule(method, pattern(path), Set.of(roles));
    }

    private static PathPattern pattern(String path) {
        return PathPatternParser.defaultInstance.parse(path);
    }
}
