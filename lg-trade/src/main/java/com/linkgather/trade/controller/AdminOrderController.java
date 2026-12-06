package com.linkgather.trade.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.AdminOrderVO;
import com.linkgather.trade.dto.AdminOverviewVO;
import com.linkgather.trade.service.AdminStatsService;
import com.linkgather.trade.service.OrderService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 平台管理端：订单查询、详情、CSV 导出与经营看板。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;
    private final AdminStatsService statsService;
    private final AdminService adminService;

    @GetMapping("/orders")
    public Result<PageResult<AdminOrderVO>> page(@RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) String orderNo,
                                                 @RequestParam(required = false) Long userId,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "10") long size) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(orderService.adminPage(status, orderNo, userId, page, Math.min(size, 100)));
    }

    /** 导出与列表同一套过滤条件；路径是字面量，优先于 /{orderNo} 匹配。 */
    @GetMapping(value = "/orders/export.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Integer status,
                                         @RequestParam(required = false) String orderNo,
                                         @RequestParam(required = false) Long userId) {
        adminService.requireAdmin(UserContext.require());
        String csv = orderService.exportCsv(status, orderNo, userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=orders.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/orders/{orderNo}")
    public Result<AdminOrderVO> detail(@PathVariable String orderNo) {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(orderService.adminDetail(orderNo));
    }

    /** Excel 导出：管理端运营数据，最多 5000 行。 */
    @GetMapping("/orders/export.xlsx")
    public ResponseEntity<byte[]> exportXlsx(@RequestParam(required = false) Integer status,
                                             @RequestParam(required = false) String orderNo,
                                             @RequestParam(required = false) Long userId) throws IOException {
        adminService.requireAdmin(UserContext.require());
        var records = orderService.adminPage(status, orderNo, userId, 1, 5000).records();
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("订单");
            String[] headers = {"订单号", "批次号", "用户ID", "活动ID", "数量", "金额", "状态", "下单时间", "支付时间"};
            Row head = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                head.createCell(i).setCellValue(headers[i]);
            }
            int rowIndex = 1;
            for (var order : records) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(order.orderNo());
                row.createCell(1).setCellValue(order.batchNo() == null ? "" : order.batchNo());
                row.createCell(2).setCellValue(order.userId());
                row.createCell(3).setCellValue(order.activityId());
                row.createCell(4).setCellValue(order.quantity());
                row.createCell(5).setCellValue(order.amount().doubleValue());
                row.createCell(6).setCellValue(order.statusText());
                row.createCell(7).setCellValue(String.valueOf(order.createTime()));
                row.createCell(8).setCellValue(order.payTime() == null ? "" : String.valueOf(order.payTime()));
            }
            workbook.write(out);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=orders.xlsx")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(out.toByteArray());
        }
    }

    @GetMapping("/stats/overview")
    public Result<AdminOverviewVO> overview() {
        adminService.requireAdmin(UserContext.require());
        return Result.ok(statsService.overview());
    }
}
