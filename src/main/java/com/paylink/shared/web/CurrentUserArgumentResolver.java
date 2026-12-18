package com.paylink.shared.web;

import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.error.UnauthorizedException;
import com.paylink.shared.port.AccountPort;
import java.util.UUID;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Placeholder authentication: the caller sends {@code X-User-Id}. The role is read from the
 * database, never from the request, so a customer cannot claim to be an admin. There is no secret,
 * so this is for development and tests only; replace it with a JWT filter (see
 * docs/wallet-fraud-support.md).
 */
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String HEADER = "X-User-Id";

    private final AccountPort accounts;

    public CurrentUserArgumentResolver(AccountPort accounts) {
        this.accounts = accounts;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CurrentUser.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        String header = webRequest.getHeader(HEADER);
        if (header == null || header.isBlank()) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Missing " + HEADER + " header");
        }
        UUID id;
        try {
            id = UUID.fromString(header.trim());
        } catch (IllegalArgumentException e) {
            throw new UnauthorizedException("UNAUTHENTICATED", "Invalid " + HEADER + " header");
        }
        AccountSnapshot account =
                accounts.find(id)
                        .orElseThrow(
                                () -> new UnauthorizedException("UNAUTHENTICATED", "Unknown user"));
        return new CurrentUser(account.userId(), account.role());
    }
}
