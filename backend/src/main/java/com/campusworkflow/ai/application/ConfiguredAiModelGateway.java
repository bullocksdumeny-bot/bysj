package com.campusworkflow.ai.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class ConfiguredAiModelGateway implements AiModelGateway {
    private static final Logger log = LoggerFactory.getLogger(ConfiguredAiModelGateway.class);
    private final ObjectMapper mapper;
    private final HttpClient client;
    private final String baseUrl, apiKey, model;
    private final Duration connectTimeout, readTimeout;
    private final int maxRetries, maxOutputTokens;
    private final boolean enabled, thinkingEnabled;
    private final long retryBaseDelay;

    public ConfiguredAiModelGateway(ObjectMapper mapper,
            @Value("${ai.enabled:false}") boolean enabled,
            @Value("${ai.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${ai.api-key:}") String apiKey,
            @Value("${ai.model:deepseek-v4-flash}") String model,
            @Value("${ai.connect-timeout:PT5S}") Duration connectTimeout,
            @Value("${ai.read-timeout:PT20S}") Duration readTimeout,
            @Value("${ai.max-retries:2}") int maxRetries,
            @Value("${ai.retry-base-delay:100}") long retryBaseDelay,
            @Value("${ai.max-output-tokens:2048}") int maxOutputTokens,
            @Value("${ai.thinking-enabled:false}") boolean thinkingEnabled) {
        this.mapper=mapper; this.enabled=enabled; this.baseUrl=baseUrl; this.apiKey=apiKey; this.model=model;
        this.connectTimeout=connectTimeout; this.readTimeout=readTimeout; this.maxRetries=Math.max(0,maxRetries);
        this.retryBaseDelay=Math.max(0,retryBaseDelay); this.maxOutputTokens=maxOutputTokens; this.thinkingEnabled=thinkingEnabled;
        this.client=HttpClient.newBuilder().connectTimeout(connectTimeout).build();
    }

    @Override public AiModelResult generate(String systemPrompt, String userRequirement, Duration ignored) {
        if (!enabled) throw new AiGatewayException(AiGatewayException.Code.DISABLED,"AI is disabled");
        if (apiKey==null || apiKey.isBlank()) throw new AiGatewayException(AiGatewayException.Code.NOT_CONFIGURED,"AI provider is not configured");
        if (baseUrl==null || baseUrl.isBlank() || model==null || model.isBlank()) throw new AiGatewayException(AiGatewayException.Code.NOT_CONFIGURED,"AI provider is not configured");
        long started=System.nanoTime(); int attempt=0;
        while (true) {
            try {
                HttpRequest request=HttpRequest.newBuilder(URI.create(endpoint(baseUrl)))
                        .timeout(readTimeout).header("Authorization","Bearer "+apiKey).header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestJson(systemPrompt,userRequirement))).build();
                HttpResponse<String> response=client.send(request,HttpResponse.BodyHandlers.ofString());
                int status=response.statusCode();
                if (status>=200 && status<300) return parseResponse(response.body(), started);
                AiGatewayException.Code code=mapStatus(status);
                if (retryable(status) && attempt++<maxRetries) { backoff(response,attempt); continue; }
                throw new AiGatewayException(code,"AI provider request failed");
            } catch (java.net.http.HttpTimeoutException e) {
                if (attempt++<maxRetries) { backoff(null,attempt); continue; }
                throw new AiGatewayException(AiGatewayException.Code.TIMEOUT,"AI provider timed out");
            } catch (IOException e) {
                if (attempt++<maxRetries) { backoff(null,attempt); continue; }
                throw new AiGatewayException(AiGatewayException.Code.PROVIDER_UNAVAILABLE,"AI provider unavailable");
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AiGatewayException(AiGatewayException.Code.PROVIDER_UNAVAILABLE,"AI request interrupted"); }
        }
    }

    private AiModelResult parseResponse(String body,long started) {
        try {
            JsonNode root=mapper.readTree(body); JsonNode choices=root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) throw new AiGatewayException(AiGatewayException.Code.INVALID_RESPONSE,"AI response has no choices");
            JsonNode choice=choices.get(0); String finish=choice.path("finish_reason").asText("");
            if ("length".equals(finish) || "content_filter".equals(finish) || "insufficient_system_resource".equals(finish)) throw new AiGatewayException(AiGatewayException.Code.INVALID_RESPONSE,"AI response was incomplete");
            String content=choice.path("message").path("content").asText("").trim(); if(content.isBlank()) throw new AiGatewayException(AiGatewayException.Code.INVALID_RESPONSE,"AI response content is empty");
            JsonNode output=mapper.readTree(stripFence(content)); if(!output.isObject()) throw new AiGatewayException(AiGatewayException.Code.OUTPUT_VALIDATION_FAILED,"AI output must be a JSON object");
            JsonNode usage=root.path("usage"); return new AiModelResult(output,root.path("model").asText(model),"v1",(System.nanoTime()-started)/1_000_000,usage.path("prompt_tokens").isNumber()?usage.path("prompt_tokens").asInt():null,usage.path("completion_tokens").isNumber()?usage.path("completion_tokens").asInt():null);
        } catch (AiGatewayException e) { throw e; } catch (Exception e) { throw new AiGatewayException(AiGatewayException.Code.INVALID_RESPONSE,"AI response is invalid"); }
    }
    private String requestJson(String system,String user) throws IOException { return mapper.writeValueAsString(java.util.Map.of("model",model,"messages",java.util.List.of(java.util.Map.of("role","system","content",system+" Return JSON only."),java.util.Map.of("role","user","content",user)),"response_format",java.util.Map.of("type","json_object"),"stream",false,"max_tokens",maxOutputTokens,"thinking",java.util.Map.of("type",thinkingEnabled?"enabled":"disabled"))); }
    private String endpoint(String base){ return base.replaceAll("/+$","")+"/chat/completions"; }
    private boolean retryable(int s){return s==429||s==500||s==502||s==503||s==504;}
    private AiGatewayException.Code mapStatus(int s){return s==401||s==403?AiGatewayException.Code.AUTHENTICATION_FAILED:s==402?AiGatewayException.Code.INSUFFICIENT_BALANCE:s==429?AiGatewayException.Code.RATE_LIMITED:(s>=500?AiGatewayException.Code.PROVIDER_UNAVAILABLE:AiGatewayException.Code.INVALID_REQUEST);}
    private void backoff(HttpResponse<?> r,int attempt){try{long delay=retryBaseDelay*(1L<<(Math.min(attempt-1,6))); if(r!=null){var retryAfter=r.headers().firstValue("Retry-After"); if(retryAfter.isPresent()){try{delay=Math.min(Long.parseLong(retryAfter.get())*1000,10000);}catch(NumberFormatException ignored){}}} Thread.sleep(Math.min(delay,10000));}catch(InterruptedException e){Thread.currentThread().interrupt();}}
    private String stripFence(String s){if(s.startsWith("```")&&s.endsWith("```")){int n=s.indexOf('\n'); return n>0?s.substring(n+1,s.length()-3).trim():s.substring(3,s.length()-3).trim();}return s;}
    public boolean available(){return enabled&&apiKey!=null&&!apiKey.isBlank()&&baseUrl!=null&&!baseUrl.isBlank()&&model!=null&&!model.isBlank();}
}
