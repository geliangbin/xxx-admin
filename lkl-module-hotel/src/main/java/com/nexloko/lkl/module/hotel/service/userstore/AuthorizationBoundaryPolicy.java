package com.nexloko.lkl.module.hotel.service.userstore;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** Pure account-boundary rules shared by the hotel administration guards. */
public final class AuthorizationBoundaryPolicy {
    private AuthorizationBoundaryPolicy() {
    }

    public static boolean isAssignableStoreRole(String roleCode) {
        return "store_admin".equals(roleCode) || "store_staff".equals(roleCode);
    }

    public static boolean hasFullStoreScope(Collection<Long> targetStores, Collection<Long> operatorStores) {
        if (targetStores == null || targetStores.isEmpty() || targetStores.contains(null)
                || operatorStores == null || operatorStores.isEmpty()) {
            return false;
        }
        Set<Long> authorized = new HashSet<>(operatorStores);
        return authorized.containsAll(targetStores);
    }

    public static boolean canReadUser(boolean self, boolean platformTarget,
                                      Collection<Long> targetStores, Collection<Long> operatorStores) {
        return self || (!platformTarget && hasFullStoreScope(targetStores, operatorStores));
    }

    public static boolean canManageUser(boolean storeAdministrator, boolean self, boolean platformTarget,
                                        Collection<String> targetRoleCodes, Collection<Long> targetStores,
                                        Collection<Long> operatorStores, boolean createdByOperator) {
        if (!storeAdministrator || self || platformTarget || targetRoleCodes == null
                || operatorStores == null || operatorStores.isEmpty()) {
            return false;
        }
        for (String roleCode : targetRoleCodes) {
            if (!isAssignableStoreRole(roleCode)) {
                return false;
            }
        }
        // A new account receives roles and stores sequentially within the create transaction.
        if (targetStores == null || targetStores.isEmpty()) {
            return createdByOperator;
        }
        return !targetRoleCodes.isEmpty() && hasFullStoreScope(targetStores, operatorStores);
    }
}
