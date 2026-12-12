package by.gendarme.billingservice.security;

import by.gendarme.billingservice.exception.ForbiddenException;

public final class AdminGuard {
    private AdminGuard() {
    }

    public static void requireAdmin(UserContext user) {
        if (!user.isAdmin()) {
            throw new ForbiddenException("Admin role is required");
        }
    }
}
