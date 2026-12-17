package com.tenantly.crm.web.dto;

import java.util.List;

public record CursorPage<T>(List<T> items, String nextCursor) { }
