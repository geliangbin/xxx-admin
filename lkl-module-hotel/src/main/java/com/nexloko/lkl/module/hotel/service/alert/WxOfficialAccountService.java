package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindQrCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindUserRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxManualBindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxMockScanReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxUserBindPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import me.chanjar.weixin.common.error.WxErrorException;

import java.util.List;

public interface WxOfficialAccountService {

    WxBindQrCodeDO createBindQrCode(WxBindQrCreateReqVO reqVO) throws WxErrorException;

    PageResult<WxUserBindDO> getUserBindPage(WxUserBindPageReqVO reqVO);

    List<WxBindUserRespVO> getBindableUsers(Long storeId, String keyword);

    Long manualBind(WxManualBindReqVO reqVO);

    WxUserBindDO simulateScan(WxMockScanReqVO reqVO);

    WxUserBindDO handleSubscribeOrScan(String openid, String eventKey);

    void markUnsubscribe(String openid);

    /**
     * 按后台用户最新的门店授权重新同步公众号多店绑定。
     *
     * @param userId 后台用户 ID
     * @return 本次同步后处于已绑定状态的门店数量
     */
    int syncUserStoreBindings(Long userId);
}
