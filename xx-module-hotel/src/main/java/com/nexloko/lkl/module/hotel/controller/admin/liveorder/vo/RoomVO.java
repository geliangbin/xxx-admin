package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

public class RoomVO {

    private Long id;
    private String name;
    private Long buildId;
    private Long floorId;
    private Long typeId;
    private String num;
    private String nickNum;
    private Integer status;
    private String deviceId;
    private String cleanState;

    public Long getId() {
        return id;
    }

    public RoomVO setId(Long id) {
        this.id = id;
        return this;
    }

    public String getName() {
        return name;
    }

    public RoomVO setName(String name) {
        this.name = name;
        return this;
    }

    public Long getBuildId() {
        return buildId;
    }

    public RoomVO setBuildId(Long buildId) {
        this.buildId = buildId;
        return this;
    }

    public Long getFloorId() {
        return floorId;
    }

    public RoomVO setFloorId(Long floorId) {
        this.floorId = floorId;
        return this;
    }

    public Long getTypeId() {
        return typeId;
    }

    public RoomVO setTypeId(Long typeId) {
        this.typeId = typeId;
        return this;
    }

    public String getNum() {
        return num;
    }

    public RoomVO setNum(String num) {
        this.num = num;
        return this;
    }

    public String getNickNum() {
        return nickNum;
    }

    public RoomVO setNickNum(String nickNum) {
        this.nickNum = nickNum;
        return this;
    }

    public Integer getStatus() {
        return status;
    }

    public RoomVO setStatus(Integer status) {
        this.status = status;
        return this;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public RoomVO setDeviceId(String deviceId) {
        this.deviceId = deviceId;
        return this;
    }

    public String getCleanState() {
        return cleanState;
    }

    public RoomVO setCleanState(String cleanState) {
        this.cleanState = cleanState;
        return this;
    }
}