package com.nexloko.lkl.module.hotel.service.sectorpassword;

import org.springframework.stereotype.Component;

@Component
public class PhysicalCardPasswordPermission {

    private static final String PERMISSION = "hotel:write-card:sector-password";

    private final CardSectorPasswordPermission permissions;

    public PhysicalCardPasswordPermission(CardSectorPasswordPermission permissions) {
        this.permissions = permissions;
    }

    public boolean isGranted() {
        return permissions.hasPermission(PERMISSION);
    }
}
