package by.gendarme.paymentservice.security;

import by.gendarme.paymentservice.exception.ForbiddenException;

public final class AdminGuard {
    private AdminGuard() {
    }

    public static void requireAdmin(UserContext user) {
        if (!user.isAdmin()) {
            throw new ForbiddenException("Admin role is required");
        }
    }
}
