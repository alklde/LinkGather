package com.linkgather.app.file;

import com.linkgather.app.config.UploadProperties;
import com.linkgather.common.api.Result;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final long MAX_SIZE = 5 * 1024 * 1024;

    private final UploadProperties uploadProperties;

    @PostMapping
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.UPLOAD_FAILED, "文件为空");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ResultCode.UPLOAD_FAILED, "图片不能超过 5MB");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED.contains(ext)) {
            throw new BizException(ResultCode.UPLOAD_FAILED, "只支持 jpg/png/webp/gif");
        }
        try {
            Path dir = Path.of(uploadProperties.getDir()).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            file.transferTo(dir.resolve(name).toFile());
            return Result.ok(Map.of("url", uploadProperties.getUrlPrefix() + "/" + name));
        } catch (IOException e) {
            log.warn("文件上传失败", e);
            throw new BizException(ResultCode.UPLOAD_FAILED);
        }
    }
}
