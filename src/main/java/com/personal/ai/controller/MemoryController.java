
package com.personal.ai.controller;

import com.personal.ai.service.MemoryExtractService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/memory")
public class MemoryController {

    private final MemoryExtractService memoryExtractService;

    public MemoryController(MemoryExtractService memoryExtractService) {
        this.memoryExtractService = memoryExtractService;
    }

    // 일반 대화에서 중요한 기억 추출
    @PostMapping("/extract")
    public MemoryResponse extract(@RequestBody MemoryRequest request) {
        return new MemoryResponse(
                memoryExtractService.extract(
                        request.message(),
                        request.memory()
                )
        );
    }

    // 기존 기억 중복 정리
    @PostMapping("/organize")
    public MemoryResponse organize(@RequestBody MemoryRequest request) {
        return new MemoryResponse(
                memoryExtractService.organize(request.memory())
        );
    }

    public record MemoryRequest(
            String message,
            List<String> memory
    ) {}

    public record MemoryResponse(
            List<String> facts
    ) {}
}
