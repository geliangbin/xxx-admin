package com.nexloko.lkl.module.hotel.service.roomextension;

import java.util.*;
import javax.validation.*;

import com.nexloko.lkl.module.hotel.controller.admin.roomextension.dto.RoomExtensionApproveDTO;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.transaction.annotation.Transactional;

/**
 * 续房 Service 接口
 *
 * @author 耐克斯
 */
public interface RoomExtensionService {

    /**
     * 创建续房
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createRoomExtension(@Valid RoomExtensionSaveReqVO createReqVO);

    /**
     * 更新续房
     *
     * @param updateReqVO 更新信息
     */
    void updateRoomExtension(@Valid RoomExtensionSaveReqVO updateReqVO);

    /**
     * 删除续房
     *
     * @param id 编号
     */
    void deleteRoomExtension(Long id);

    /**
    * 批量删除续房
    *
    * @param ids 编号
    */
    void deleteRoomExtensionListByIds(List<Long> ids);

    /**
     * 获得续房
     *
     * @param id 编号
     * @return 续房
     */
    RoomExtensionDO getRoomExtension(Long id);

    /**
     * 获得续房分页
     *
     * @param pageReqVO 分页查询
     * @return 续房分页
     */
    PageResult<RoomExtensionDO> getRoomExtensionPage(RoomExtensionPageReqVO pageReqVO);



    /**
     * 完结续房申请
     *
     * @param requestId 申请ID
     * @param chatId 消息ID
     * @param storeId 门店ID
     */
    void approve(Long requestId, Long chatId, Long storeId);


    @Transactional(rollbackFor = Exception.class)
    void approve(RoomExtensionApproveDTO dto);

    /**
     * 拒绝续房申请
     *
     * @param requestId 申请ID
     * @param chatId 消息ID
     * @param storeId 门店ID
     * @param reason 拒绝原因
     */
    void rejectRequest(Long requestId, Long chatId, Long storeId, String reason);
}