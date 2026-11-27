package com.wuhanbus.pro.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuhanbus.pro.config.AppProperties;
import com.wuhanbus.pro.data.ImportReport;
import com.wuhanbus.pro.service.ImportService;
import com.wuhanbus.pro.support.ApiException;
import com.wuhanbus.pro.support.ErrorCode;

import io.swagger.v3.oas.annotations.Hidden;

/** 内部运维入口：默认不暴露，配了 app.admin.token 才可用。 */
@Hidden
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    public static final String TOKEN_HEADER = "X-Admin-Token";

    private final ImportService importService;
    private final AppProperties properties;

    public AdminController(ImportService importService, AppProperties properties) {
        this.importService = importService;
        this.properties = properties;
    }

    @PostMapping("/reimport")
    public ImportReport reimport(
            @RequestHeader(value = TOKEN_HEADER, required = false) String token) {

        String expected = properties.adminToken();
        if (expected == null || expected.isBlank()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Not Found");
        }
        if (token == null || !MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "token 不正确");
        }

        try {
            return importService.importFrom(Path.of(properties.dataPath()), "admin");
        } catch (IOException e) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "导入失败：文件读不了", Map.of());
        }
    }
}
