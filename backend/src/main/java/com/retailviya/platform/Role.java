package com.retailviya.platform;

import java.util.EnumSet;
import java.util.Set;

public enum Role {
    OWNER(EnumSet.allOf(Permission.class)),
    MANAGER(EnumSet.complementOf(EnumSet.of(Permission.MANAGE_USERS, Permission.MANAGE_BUSINESS))),
    REVIEWER(EnumSet.of(Permission.CAPTURE, Permission.REVIEW, Permission.VIEW_COST)),
    OPERATOR(EnumSet.of(Permission.CAPTURE));

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public boolean can(Permission permission) {
        return permissions.contains(permission);
    }

    public Set<Permission> permissions() {
        return permissions;
    }
}
