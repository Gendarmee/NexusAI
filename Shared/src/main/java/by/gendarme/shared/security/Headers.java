package by.gendarme.shared.security;

/**
 * Headers injected by the gateway and trusted by downstream services.
 */
public final class Headers {
    public static final String USER_ID = "X-User-Id";
    public static final String USER_EMAIL = "X-User-Email";
    public static final String USER_NAME = "X-User-Name";
    public static final String USER_ROLES = "X-User-Roles";
    public static final String REQUEST_ID = "X-Request-Id";
    public static final String INTERNAL_TOKEN = "X-Internal-Token";
    public static final String API_KEY_PREFIX = "X-Api-Key-Prefix";
    public static final String RATE_LIMIT_REMAINING = "X-RateLimit-Remaining";
    public static final String TOKENS_CHARGED = "X-Nexus-Tokens-Charged";
    public static final String BALANCE_AFTER = "X-Nexus-Balance-After";
    public static final String CONVERSATION_ID = "X-Conversation-Id";

    private Headers() {
    }
}
