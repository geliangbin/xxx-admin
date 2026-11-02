package com.nexloko.lkl.module.hotel.service.userstore;

import java.util.Arrays;
import java.util.Collections;

/** Runs without Spring/Maven, exercising the same policy used by the service guards. */
public final class AuthorizationBoundaryPolicyOfflineTest {
    public static void main(String[] args) {
        check(AuthorizationBoundaryPolicy.isAssignableStoreRole("store_admin"), "store admin role");
        check(AuthorizationBoundaryPolicy.isAssignableStoreRole("store_staff"), "store staff role");
        check(!AuthorizationBoundaryPolicy.isAssignableStoreRole("store_manager"), "retired manager");
        check(!AuthorizationBoundaryPolicy.isAssignableStoreRole("platform_admin"), "platform escalation");
        check(!AuthorizationBoundaryPolicy.isAssignableStoreRole(null), "missing role");
        check(AuthorizationBoundaryPolicy.hasFullStoreScope(Arrays.asList(47L), Arrays.asList(47L, 51L)),
                "assigned store subset");
        check(!AuthorizationBoundaryPolicy.hasFullStoreScope(Collections.emptyList(), Arrays.asList(47L)),
                "unassigned target");
        check(!AuthorizationBoundaryPolicy.hasFullStoreScope(Arrays.asList(47L), Collections.emptyList()),
                "unassigned operator");
        check(!AuthorizationBoundaryPolicy.hasFullStoreScope(Arrays.asList(47L, 99L), Arrays.asList(47L, 51L)),
                "mixed target cannot be taken over");
        check(!AuthorizationBoundaryPolicy.hasFullStoreScope(Arrays.asList(99L), Arrays.asList(47L, 51L)),
                "foreign store");
        check(!AuthorizationBoundaryPolicy.hasFullStoreScope(Arrays.asList(47L, null), Arrays.asList(47L)),
                "malformed grants");
        check(AuthorizationBoundaryPolicy.canReadUser(true, true, Collections.emptyList(), Collections.emptyList()),
                "self read");
        check(!AuthorizationBoundaryPolicy.canReadUser(false, true, Arrays.asList(47L), Arrays.asList(47L)),
                "platform target hidden");
        check(!AuthorizationBoundaryPolicy.canManageUser(false, false, false, Arrays.asList("store_staff"),
                Arrays.asList(47L), Arrays.asList(47L), false), "staff cannot manage");
        check(!AuthorizationBoundaryPolicy.canManageUser(true, true, false, Arrays.asList("store_admin"),
                Arrays.asList(47L), Arrays.asList(47L), false), "self escalation");
        check(!AuthorizationBoundaryPolicy.canManageUser(true, false, false, Arrays.asList("store_manager"),
                Arrays.asList(47L), Arrays.asList(47L), false), "manager target rejected");
        check(!AuthorizationBoundaryPolicy.canManageUser(true, false, false, Collections.emptyList(),
                Collections.emptyList(), Arrays.asList(47L), false), "orphan target rejected");
        check(AuthorizationBoundaryPolicy.canManageUser(true, false, false, Collections.emptyList(),
                Collections.emptyList(), Arrays.asList(47L), true), "new own account can receive roles");
        check(AuthorizationBoundaryPolicy.canManageUser(true, false, false, Arrays.asList("store_staff"),
                Collections.emptyList(), Arrays.asList(47L), true), "new own account can receive stores after roles");
        check(!AuthorizationBoundaryPolicy.canManageUser(true, false, true, Arrays.asList("store_staff"),
                Collections.emptyList(), Arrays.asList(47L), true), "new account cannot bypass platform protection");
        check(AuthorizationBoundaryPolicy.canManageUser(true, false, false, Arrays.asList("store_staff"),
                Arrays.asList(47L), Arrays.asList(47L, 51L), false), "scoped employee manageable");
        System.out.println("AuthorizationBoundaryPolicyOfflineTest: 21 checks passed");
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
