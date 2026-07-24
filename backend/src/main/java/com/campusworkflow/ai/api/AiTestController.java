package com.campusworkflow.ai.api;

import com.campusworkflow.ai.application.AiTestSuiteService;
import com.campusworkflow.common.api.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai/workflow")
public class AiTestController {
    private final AiTestSuiteService service;
    public AiTestController(AiTestSuiteService service){this.service=service;}
    @PostMapping("/sessions/{sessionId}/revisions/{revisionId}/test-suite") @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<AiTestViews.Suite> generate(@PathVariable long sessionId,@PathVariable long revisionId){return ApiResponse.success(service.generate(sessionId,revisionId));}
    @GetMapping("/test-suites/{id}") @PreAuthorize("hasAnyAuthority('workflow:design','workflow:review')")
    public ApiResponse<AiTestViews.Suite> get(@PathVariable long id){return ApiResponse.success(service.load(id));}
    @PostMapping("/test-suites/{id}/run") @PreAuthorize("hasAuthority('workflow:design')")
    public ApiResponse<AiTestViews.Run> run(@PathVariable long id){return ApiResponse.success(service.run(id));}
}
