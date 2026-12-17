package com.paylink.payment.api;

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
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
