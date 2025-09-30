package com.example.docuqa.controller;

import com.example.docuqa.model.QaRequest;
import com.example.docuqa.model.QaResponse;
import com.example.docuqa.service.QaService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

// OpenAPI / Swagger annotations
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.media.ExampleObject;

@RestController
@RequestMapping("/api/qa")
@Tag(name = "QA", description = "文件問答相關接口")
public class QaController {
  private final QaService qaService;

  public QaController(QaService qaService) { this.qaService = qaService; }

  @PostMapping("/query")
  @Operation(
          summary = "問答查詢",
          description = """
          根據已索引的文檔進行檢索並生成回答。
          ⚠️ 使用前請先調用 `/api/docs/ingest` 上傳文檔。
          """
  )
  @RequestBody(
          description = "問題與檢索段落數 k（可選，預設 5，最大 10）",
          required = true,
          content = @Content(
                  mediaType = "application/json",
                  schema = @Schema(implementation = QaRequest.class),
                  examples = {
                          @ExampleObject(
                                  name = "basic",
                                  value = "{\"question\":\"小綠色 是什麼？\", \"k\": 5}"
                          ),
                          @ExampleObject(
                                  name = "only-question",
                                  value = "{\"question\":\"產品特點\"}"
                          )
                  }
          )
  )
  @ApiResponses({
          @ApiResponse(
                  responseCode = "200",
                  description = "成功",
                  content = @Content(schema = @Schema(implementation = QaResponse.class))
          ),
          @ApiResponse(responseCode = "400", description = "請求不合法（參數校驗失敗）"),
          @ApiResponse(responseCode = "500", description = "服務端錯誤")
  })
  public QaResponse query(@Valid @org.springframework.web.bind.annotation.RequestBody QaRequest req) throws Exception {
    int k = (req.k() == null || req.k() <= 0) ? 5 : Math.min(req.k(), 10);
    return qaService.answer(req.question(), k);
  }
}
