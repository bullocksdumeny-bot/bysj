package com.campusworkflow.workflowruntime.api;
import jakarta.validation.constraints.NotBlank; import jakarta.validation.constraints.NotNull; import jakarta.validation.constraints.Size; import java.time.LocalDateTime;
public final class TaskCenterRequests { private TaskCenterRequests() {}
 public record Transfer(@NotNull Long targetUserId,@Size(max=500) String reason) {}
 public record Delegation(@NotNull Long delegateUserId,@NotNull LocalDateTime startsAt,@NotNull LocalDateTime endsAt,@Size(max=500) String reason) {}
 public record Nudge(@Size(max=500) String reason) {}
}
