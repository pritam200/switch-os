package com.switchos.auth;

import com.switchos.user.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

@Component
public class SessionLogin {

    private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextRepository repository = new HttpSessionSecurityContextRepository();

    private final JdbcClient jdbc;

    public SessionLogin(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void endOtherSessions(UUID userId, HttpServletRequest request) {
        var current = request.getSession(false);
        jdbc.sql("delete from spring_session where principal_name = ? and session_id <> ?")
                .params(userId.toString(), current == null ? "" : current.getId())
                .update();
    }

    public SwitchosPrincipal signIn(AppUser user, HttpServletRequest request, HttpServletResponse response) {
        SwitchosPrincipal principal = new SwitchosPrincipal(user.getId(), user.getEmail(), user.isAdmin());
        var authorities = user.isAdmin()
                ? List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_ADMIN"))
                : List.of(new SimpleGrantedAuthority("ROLE_USER"));
        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = holder.createEmptyContext();
        context.setAuthentication(authentication);
        holder.setContext(context);
        repository.saveContext(context, request, response);
        return principal;
    }
}
