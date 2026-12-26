package com.krikbuzz.config;

import com.krikbuzz.model.Role;
import com.krikbuzz.service.AuthService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** The only way to get an admin: ADMIN_EMAIL and ADMIN_PASSWORD in the server's environment. */
@Component
@Order(2)
public class AdminBootstrap implements ApplicationRunner {
    private final AuthService auth;
    private final AppProperties props;

    public AdminBootstrap(AuthService auth, AppProperties props) {
        this.auth = auth;
        this.props = props;
    }

    @Override public void run(ApplicationArguments args) {
        auth.ensureAccount("Match Admin", props.admin(), Role.ADMIN);
    }
}
