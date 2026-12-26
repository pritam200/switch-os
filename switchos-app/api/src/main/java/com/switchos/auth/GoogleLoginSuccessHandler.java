package com.switchos.auth;

import com.switchos.config.SwitchosProperties;
import com.switchos.growth.ReferralService;
import com.switchos.user.AppUser;
import com.switchos.user.UserAccounts;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserAccounts accounts;
    private final SessionLogin sessionLogin;
    private final String webBaseUrl;

    private final ReferralService referrals;

    public GoogleLoginSuccessHandler(UserAccounts accounts, SessionLogin sessionLogin, SwitchosProperties properties,
                                     ReferralService referrals) {
        this.referrals = referrals;
        this.accounts = accounts;
        this.sessionLogin = sessionLogin;
        this.webBaseUrl = properties.webBaseUrl();
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        if (!(authentication.getPrincipal() instanceof OidcUser oidc)
                || oidc.getEmail() == null
                || !Boolean.TRUE.equals(oidc.getEmailVerified())) {
            response.sendRedirect(webBaseUrl + "/sign-in?error=google");
            return;
        }
        AppUser user = accounts.findOrCreateByGoogle(oidc.getSubject(), oidc.getEmail(), oidc.getFullName());
        sessionLogin.signIn(user, request, response);
        if (request.getCookies() != null) {
            for (jakarta.servlet.http.Cookie c : request.getCookies()) {
                if (c.getName().equals("switchos_ref")) {
                    referrals.attribute(user.getId(), c.getValue());
                }
            }
        }
        response.sendRedirect(webBaseUrl + "/today");
    }
}
