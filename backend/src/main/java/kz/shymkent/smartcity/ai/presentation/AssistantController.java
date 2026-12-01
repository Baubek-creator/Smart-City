package kz.shymkent.smartcity.ai.presentation;

import org.springframework.security.access.prepost.PreAuthorize;

import jakarta.validation.Valid;
import kz.shymkent.smartcity.ai.application.AskAssistantUseCase;
import kz.shymkent.smartcity.ai.presentation.dto.ChatRequest;
import kz.shymkent.smartcity.shared.security.CurrentUser;
import kz.shymkent.smartcity.shared.security.UserPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Mini-project #2. Public/permitAll -- the assistant must work for a citizen who has not
 *  logged in (see {@code ai.conversation_sessions.citizen_id}, nullable by design). */
@RestController
@RequestMapping("/api/ai")
public class AssistantController {

    private final AskAssistantUseCase askAssistantUseCase;

    public AssistantController(AskAssistantUseCase askAssistantUseCase) {
        this.askAssistantUseCase = askAssistantUseCase;
    }

    @PostMapping("/chat")
    @PreAuthorize("permitAll()")
    public AskAssistantUseCase.AskResult chat(@Valid @RequestBody ChatRequest request) {
        var citizenId = CurrentUser.get().map(UserPrincipal::getUserId).orElse(null);
        return askAssistantUseCase.ask(request.sessionId(), citizenId, request.accessToken(), request.message(), request.language());
    }

    /** Replay an existing conversation -- lets the frontend restore the chat after a page
     *  reload from the {@code sessionId} it kept in local storage. Returns an empty list
     *  for an unknown id rather than 404, so a stale id degrades gracefully. */
    @GetMapping("/chat/{sessionId}")
    @PreAuthorize("permitAll()")
    public List<AskAssistantUseCase.TranscriptMessage> history(@PathVariable UUID sessionId, @RequestHeader(value = "X-Chat-Access", required = false) String accessToken) {
        return askAssistantUseCase.transcript(sessionId, CurrentUser.get().map(UserPrincipal::getUserId).orElse(null), accessToken);
    }
}
