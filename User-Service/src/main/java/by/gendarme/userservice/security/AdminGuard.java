package by.gendarme.userservice.security;

import by.gendarme.userservice.exception.ForbiddenException;

public final class AdminGuard {
    private AdminGuard() {
    }

    public static void requireAdmin(UserContext user) {
        if (!user.isAdmin()) {
            throw new ForbiddenException("Admin role is required");
        }
    }
}
