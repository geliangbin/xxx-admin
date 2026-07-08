package com.nexloko.lkl.module.hotel.service.app.chatrecord;



import com.nexloko.lkl.module.hotel.controller.app.chatrecord.dto.WorkOrderRoomLocationRespDTO;
import com.nexloko.lkl.module.hotel.controller.app.chatrecord.dto.WorkOrderSessionRespDTO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;

import java.util.List;

/**
 * 工单房间位置 Service。
 */
public interface AppWorkOrderRoomLocationService {

    /**
     * 添加客需工单，并同步写入聊天记录。
     */
    void addRoomExtension(RoomExtensionDO roomExtension);

    /**
     * 根据手机号查询工单对应房间位置。
     */
    List<WorkOrderRoomLocationRespDTO> getRoomLocationByPhone(Long storeId, String phone);

    /**
     * 根据聊天记录ID查询工单对应房间位置。
     */
    WorkOrderRoomLocationRespDTO getRoomLocationByChatId(Long chatId);

    /**
     * 查询工单会话列表，携带楼栋、楼层、房间信息。
     */
    List<WorkOrderSessionRespDTO> getWorkOrderSessionList(Long storeId, String keyword);
}