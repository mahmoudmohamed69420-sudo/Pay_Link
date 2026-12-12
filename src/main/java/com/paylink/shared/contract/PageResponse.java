package com.paylink.shared.contract;

import java.util.List;

/** Generic page wrapper for list endpoints. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems) {}
