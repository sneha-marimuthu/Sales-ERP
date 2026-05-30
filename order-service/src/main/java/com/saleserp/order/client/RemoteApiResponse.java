package com.saleserp.order.client;

public record RemoteApiResponse<T>(
        boolean success,
        String message,
        T data
) {
}
