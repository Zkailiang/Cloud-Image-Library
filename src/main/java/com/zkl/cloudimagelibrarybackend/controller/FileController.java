package com.zkl.cloudimagelibrarybackend.controller;

import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.COSObjectInputStream;
import com.qcloud.cos.utils.IOUtils;
import com.zkl.cloudimagelibrarybackend.annotation.AuthCheck;
import com.zkl.cloudimagelibrarybackend.common.BaseResponse;
import com.zkl.cloudimagelibrarybackend.common.ResultUtils;
import com.zkl.cloudimagelibrarybackend.constant.UserConstant;
import com.zkl.cloudimagelibrarybackend.exception.BusinessException;
import com.zkl.cloudimagelibrarybackend.exception.ErrorCode;
import com.zkl.cloudimagelibrarybackend.manager.CosManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;

@Slf4j
@RestController
@RequestMapping("/file")
public class FileController {

    @Resource
    private CosManager cosManager;

    /**
     * 测试文件上传
     *
     * @param multipartFile
     * @return
     */
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PostMapping("/test/upload")
    public BaseResponse<String> testUploadFile(@RequestPart("file") MultipartFile multipartFile) {
        // 文件目录
        // 获取前端上传文件名
        String filename = multipartFile.getOriginalFilename();
        // 拼接COS上要保存的路径
        String filepath = String.format("/test/%s", filename);
        // 声明临时文件对象，初始为null
        File file = null;

        try {
            // 上传文件
            // 创建系统临时文件，赋值给file
            file = File.createTempFile(filepath, null);
            // 将前端上传文件写入临时文件file
            multipartFile.transferTo(file);
            // 将临时文件file上传到COS
            cosManager.putObject(filepath, file);
            // 返回可访问的地址
            return ResultUtils.success(filepath);
        } catch (Exception e) {
            log.info("file upload error, filepath = " + filepath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "上传失败");
        } finally {
            if (file != null) {
                // 删除文件
                boolean delete = file.delete();
                if (!delete) {
                    log.info("file delete error, filepath = {}", filepath);
                }
            }
        }
    }

    /**
     * 测试文件下载
     *
     * @param filepath 文件路径
     * @param response 响应对象
     */
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @GetMapping("/test/download/")
    public void testDownloadFile(String filepath, HttpServletResponse response) throws IOException {
        COSObjectInputStream cosObjectInput = null;
        try {
            // 从COS获取文件流
            COSObject cosObject = cosManager.getObject(filepath);
            cosObjectInput = cosObject.getObjectContent();
            // 转成字节数组
            byte[] bytes = IOUtils.toByteArray(cosObjectInput);
            // 设置HTTP响应头
            response.setContentType("application/octet-stream;charset=UTF-8");
            response.setHeader("Content-Disposition", "attachment; filename=" + filepath);
            // 写入响应
            response.getOutputStream().write(bytes);
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("file download error, filepath = " + filepath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "下载失败");
        } finally {
            // 释放流
            if (cosObjectInput != null) {
                cosObjectInput.close();
            }
        }
    }

}
