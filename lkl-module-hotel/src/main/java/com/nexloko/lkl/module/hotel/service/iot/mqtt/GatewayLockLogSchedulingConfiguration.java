package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activates the persisted lock-log reconciliation loop. */
@Configuration
@EnableScheduling
public class GatewayLockLogSchedulingConfiguration {}
