package com.nexloko.lkl.module.hotel.dal.dataobject.chatquickimage;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 酒店客服快捷图片 DO
 *
 * <p>按门店隔离：每个酒店维护自己的收款码、停车码、宣传图、客服二维码等。</p>
 */
@TableName("h_chat_quick_image")
@KeySequence("h_chat_quick_image_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatQuickImageDO extends BaseDO {

    /**
     * 主键 ID
     */
    @TableId
    private Long id;

    /**
     * 所属门店 ID
     */
    private Long storeId;

    /**
     * 图片名称，例如：酒店收款二维码、停车二维码
     */
    private String name;

    /**
     * 图片类型：payment=收款码 parking=停车码 poster=宣传图 service=客服二维码 other=其他
     */
    private String imageType;

    /**
     * 图片访问地址
     */
    private String imageUrl;

    /**
     * 原始文件名
     */
    private String fileName;

    /**
     * 排序，越小越靠前
     */
    private Integer sort;

    /**
     * 状态：0=启用，1=停用
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;
}
