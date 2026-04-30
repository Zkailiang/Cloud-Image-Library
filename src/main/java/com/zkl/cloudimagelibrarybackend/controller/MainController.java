package com.zkl.cloudimagelibrarybackend.controller;

import com.zkl.cloudimagelibrarybackend.common.BaseResponse;
import com.zkl.cloudimagelibrarybackend.common.ResultUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/")
public class MainController {

    /**
     * 健康检查
     *
     * @return
     */
    @GetMapping("/health")
    public static BaseResponse<String> health() {
        return ResultUtils.success("ok");
    }
}
