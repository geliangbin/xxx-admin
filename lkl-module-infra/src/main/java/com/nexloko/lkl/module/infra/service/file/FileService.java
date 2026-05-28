//package com.nexloko.lkl.module.infra.service.file;
//
//import com.nexloko.lkl.framework.common.pojo.PageResult;
//import com.nexloko.lkl.module.infra.controller.admin.file.vo.file.FileCreateReqVO;
//import com.nexloko.lkl.module.infra.controller.admin.file.vo.file.FilePageReqVO;
//import com.nexloko.lkl.module.infra.controller.admin.file.vo.file.FilePresignedUrlRespVO;
//import com.nexloko.lkl.module.infra.dal.dataobject.file.FileDO;
//
//import javax.validation.constraints.NotEmpty;
//import java.util.List;
//
//public interface FileService {
//
//    PageResult<FileDO> getFilePage(FilePageReqVO pageReqVO);
//
//    /**
//     * 服务端上传文件
//     */
//    String createFile(@NotEmpty(message = "文件内容不能为空") byte[] content,
//                      String name, String type);
//
//    /**
//     * 获取上传预签名地址
//     */
//    FilePresignedUrlRespVO presignPutUrl(@NotEmpty(message = "文件名不能为空") String name);
//
//    /**
//     * 创建文件记录（前端直传完成后回调）
//     */
//    Long createFile(FileCreateReqVO createReqVO);
//
//    /**
//     * 查询文件
//     */
//    FileDO getFile(Long id);
//
//    /**
//     * 删除文件
//     */
//    void deleteFile(Long id) throws Exception;
//
//    /**
//     * 批量删除
//     */
//    void deleteFileList(List<Long> ids) throws Exception;
//
//    /**
//     * 获取文件内容
//     */
//    byte[] getFileContent(String clientCode, String path) throws Exception;
//}