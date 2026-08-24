package com.nexloko.lkl.module.hotel.service.iot.mqtt;
public interface UplinkEventProcessor {

    boolean support(UplinkEventContext c);


    void process(UplinkEventContext c); }