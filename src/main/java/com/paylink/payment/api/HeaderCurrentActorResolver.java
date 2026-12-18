package com.paylink.payment.api;

import com.paylink.payment.application.UnauthorizedActorException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Interim {@link CurrentActorResolver} reading {@code X-User-Id} and {@code X-User-Role} headers.
 *
 * <p>TODO(auth-adr): Replace with JWT / Spring Security principal extraction when Auth lands.
 */
@Component
public class HeaderCurrentActorResolver implements CurrentActorResolver {

  public static final String USER_ID_HEADER = "X-User-Id";
  public static final String USER_ROLE_HEADER = "X-User-Role";

  @Override
  public CurrentActor resolve(HttpServletRequest request) {
    String id = request.getHeader(USER_ID_HEADER);
    String role = request.getHeader(USER_ROLE_HEADER);
    if (id == null || role == null) {
      throw new UnauthorizedActorException("Missing authenticated actor headers");
    }
    try {
      com.paylink.shared.contract.UserRole parsed =
          com.paylink.shared.contract.UserRole.valueOf(
              role.trim().toUpperCase(java.util.Locale.ROOT));
      return new CurrentActor(java.util.UUID.fromString(id), parsed);
    } catch (RuntimeException exception) {
      throw new UnauthorizedActorException("Invalid authenticated actor headers");
    }
  }
}
