package com.insectwood.devflow.llm;

import java.io.OutputStream;
import java.util.concurrent.CompletableFuture;

import com.anthropic.core.RequestOptions;
import com.anthropic.core.http.HttpClient;
import com.anthropic.core.http.HttpRequest;
import com.anthropic.core.http.HttpRequestBody;
import com.anthropic.core.http.HttpResponse;

/**
 * Marks every request body as writable only once. Without this OkHttp resends a request by itself on
 * some responses, such as 503 with {@code Retry-After: 0}, even with SDK retries turned off.
 */
class SingleSendHttpClient implements HttpClient {

    private final HttpClient delegate;

    SingleSendHttpClient(HttpClient delegate) {
        this.delegate = delegate;
    }

    @Override
    public HttpResponse execute(HttpRequest request, RequestOptions requestOptions) {
        return delegate.execute(once(request), requestOptions);
    }

    @Override
    public CompletableFuture<HttpResponse> executeAsync(HttpRequest request, RequestOptions requestOptions) {
        return delegate.executeAsync(once(request), requestOptions);
    }

    @Override
    public void close() {
        delegate.close();
    }

    private static HttpRequest once(HttpRequest request) {
        return request.body().map(body -> request.toBuilder().body(oneShot(body)).build()).orElse(request);
    }

    private static HttpRequestBody oneShot(HttpRequestBody body) {
        return new HttpRequestBody() {
            @Override
            public void writeTo(OutputStream outputStream) {
                body.writeTo(outputStream);
            }

            @Override
            public String contentType() {
                return body.contentType();
            }

            @Override
            public long contentLength() {
                return body.contentLength();
            }

            @Override
            public boolean repeatable() {
                return false;
            }

            @Override
            public void close() {
                body.close();
            }
        };
    }
}
