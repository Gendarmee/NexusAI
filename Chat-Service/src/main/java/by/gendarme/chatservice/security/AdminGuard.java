package by.gendarme.chatservice.security;

import by.gendarme.chatservice.exception.ForbiddenException;

public final class AdminGuard {
    private AdminGuard() {
    }

    public static void requireAdmin(UserContext user) {
        if (!user.isAdmin()) {
            throw new ForbiddenException("Admin role is required");
        }
    }
}
