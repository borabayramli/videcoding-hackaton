package com.turkcell.jiracli.agile.velocity;

import com.turkcell.jiracli.agile.velocity.dto.VelocityReport;
import com.turkcell.jiracli.auth.BearerTokenFilter;
import com.turkcell.jiracli.auth.JiraCredentials;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/**
 *  GET /api/velocity — team velocity over the configured window.
 */
@RestController
public class VelocityController {

    private final VelocityService velocity;

    public VelocityController(VelocityService velocity) {
        this.velocity = velocity;
    }

    @GetMapping("/api/velocity")
    public VelocityReport velocity(
            @RequestAttribute(BearerTokenFilter.CREDENTIALS_ATTRIBUTE) JiraCredentials creds) {
        return velocity.compute(creds);
    }
}
