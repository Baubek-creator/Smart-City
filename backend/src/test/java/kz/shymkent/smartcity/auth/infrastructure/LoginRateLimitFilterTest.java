package kz.shymkent.smartcity.auth.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.junit.jupiter.api.Assertions.*;

class LoginRateLimitFilterTest {
    private LoginRateLimitFilter filter() {
        var budget = org.mockito.Mockito.mock(RequestBudget.class);
        var hits = new java.util.HashMap<String, Integer>();
        org.mockito.Mockito.when(budget.consume(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenAnswer(call -> hits.merge(call.getArgument(0) + "|" + call.getArgument(1), 1, Integer::sum)
                        <= (int) call.getArgument(2));
        return new LoginRateLimitFilter(budget, new kz.shymkent.smartcity.shared.config.AppRateLimitProperties(
                null, null, null, null, null, null, null, null, null, null, null, null),
                new kz.shymkent.smartcity.shared.security.ClientAddress(false),
                org.mockito.Mockito.mock(kz.shymkent.smartcity.audit.infrastructure.SecurityAudit.class));
    }
    @Test void changingSpoofedForwardedForDoesNotBypassLimit() throws Exception {
        var filter=filter();
        for (int i=0;i<9;i++) {
            var request=new MockHttpServletRequest("POST","/api/auth/login");
            request.setRemoteAddr("203.0.113.100");
            request.addHeader("X-Forwarded-For","1.2.3."+i);
            var response=new MockHttpServletResponse();
            filter.doFilter(request,response,new MockFilterChain());
            assertEquals(i<8 ? 200 : 429,response.getStatus(),"request "+i);
        }
    }
    @Test void anonymousComplaintCreationIsThrottled() throws Exception {
        var filter=filter();
        for (int i=0;i<7;i++) {
            var request=new MockHttpServletRequest("POST","/api/complaints");
            request.setRemoteAddr("192.0.2.55");
            var response=new MockHttpServletResponse();
            filter.doFilter(request,response,new MockFilterChain());
            assertEquals(i<6 ? 200 : 429,response.getStatus());
        }
    }
}
