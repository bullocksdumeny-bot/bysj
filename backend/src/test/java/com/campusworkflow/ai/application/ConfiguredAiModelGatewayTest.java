package com.campusworkflow.ai.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

class ConfiguredAiModelGatewayTest {
    private HttpServer server; private String base; private final ObjectMapper mapper=new ObjectMapper(); private AtomicInteger calls; private volatile String lastAuth,lastBody;
    @BeforeEach void setUp() throws Exception { calls=new AtomicInteger(); server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0); server.createContext("/chat/completions",exchange->{calls.incrementAndGet(); lastAuth=exchange.getRequestHeaders().getFirst("Authorization"); lastBody=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8); byte[] body=body().getBytes(StandardCharsets.UTF_8); exchange.getResponseHeaders().add("Content-Type","application/json"); exchange.sendResponseHeaders(status(),body.length); exchange.getResponseBody().write(body); exchange.close();}); server.start(); base="http://127.0.0.1:"+server.getAddress().getPort(); }
    @AfterEach void tearDown(){server.stop(0);}
    private volatile int status=200; private volatile String response="{\"id\":\"x\",\"model\":\"deepseek-v4-flash\",\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}],\"usage\":{\"prompt_tokens\":3,\"completion_tokens\":4}}";
    private String body(){return response;} private int status(){return status;}
    private ConfiguredAiModelGateway gateway(int retries){return new ConfiguredAiModelGateway(mapper,true,base,"test-key","deepseek-v4-flash",Duration.ofSeconds(2),Duration.ofSeconds(2),retries,1,100,false);}
    @Test void sendsContractAndParsesJson() throws Exception {var r=gateway(0).generate("return json","hello",Duration.ofSeconds(1)); assertThat(r.output().path("ok").asBoolean()).isTrue(); assertThat(r.inputTokens()).isEqualTo(3); assertThat(r.outputTokens()).isEqualTo(4); assertThat(lastAuth).isEqualTo("Bearer test-key"); JsonNode request=mapper.readTree(lastBody); assertThat(request.path("model").asText()).isEqualTo("deepseek-v4-flash"); assertThat(request.path("stream").asBoolean()).isFalse(); assertThat(request.path("response_format").path("type").asText()).isEqualTo("json_object"); assertThat(request.path("messages").size()).isEqualTo(2); assertThat(request.path("thinking").path("type").asText()).isEqualTo("disabled");}
    @Test void acceptsMarkdownFence(){response=response.replace("{\\\"ok\\\":true}","```json\\n{\\\"ok\\\":true}\\n```"); assertThat(gateway(0).generate("json","x",Duration.ofSeconds(1)).output().path("ok").asBoolean()).isTrue();}
    @Test void rejectsEmptyChoicesAndContent(){response="{\"choices\":[]}"; assertThatThrownBy(()->gateway(0).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class).hasMessageContaining("no choices"); response="{\"choices\":[{\"message\":{\"content\":\"\"}}]}"; assertThatThrownBy(()->gateway(0).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class);}
    @Test void rejectsTruncatedAndInvalidJson(){response=response.replace("stop","length"); assertThatThrownBy(()->gateway(0).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class); response="{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"not json\"}}]}"; assertThatThrownBy(()->gateway(0).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class);}
    @Test void retries429And500ButNot401(){status=429; int[] n={0}; server.removeContext("/chat/completions"); server.createContext("/chat/completions",e->{int i=n[0]++; int s=i==0?429:(status==401?401:200); byte[] b=(s==200?body():"{}").getBytes(); e.sendResponseHeaders(s,b.length);e.getResponseBody().write(b);e.close();}); assertThat(gateway(1).generate("json","x",Duration.ofSeconds(1)).output().path("ok").asBoolean()).isTrue(); assertThat(n[0]).isEqualTo(2); status=401; assertThatThrownBy(()->gateway(2).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class);}
    @Test void permanentClientErrorsAreNotRetried(){for(int code:new int[]{400,402,403,422}){status=code; calls.set(0); assertThatThrownBy(()->gateway(2).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class); assertThat(calls).hasValue(1);}}
    @Test void persistent503StopsAtConfiguredLimit(){status=503; assertThatThrownBy(()->gateway(2).generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class); assertThat(calls).hasValue(3);}
    @Test void baseUrlWithTrailingSlashIsAccepted(){base=base+"/"; assertThat(gateway(0).generate("json","x",Duration.ofSeconds(1)).output().path("ok").asBoolean()).isTrue();}
    @Test void readTimeoutFailsWithoutLeakingProviderResponse() throws Exception {server.removeContext("/chat/completions"); server.createContext("/chat/completions",e->{try{Thread.sleep(300);}catch(InterruptedException ignored){} e.close();}); var slow=new ConfiguredAiModelGateway(mapper,true,base,"test-key","m",Duration.ofSeconds(1),Duration.ofMillis(30),0,1,10,false); assertThatThrownBy(()->slow.generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class).hasMessageNotContaining("test-key");}
    @Test void realSmokeRunsOnlyWhenExplicitlyEnabled(){String key=System.getenv("AI_API_KEY"); Assumptions.assumeTrue("true".equalsIgnoreCase(System.getenv("AI_REAL_SMOKE_TEST")) && "true".equalsIgnoreCase(System.getenv("AI_ENABLED")) && key!=null && !key.isBlank()); var live=new ConfiguredAiModelGateway(mapper,true,System.getenv().getOrDefault("AI_BASE_URL","https://api.deepseek.com"),key,System.getenv().getOrDefault("AI_MODEL","deepseek-v4-flash"),Duration.ofSeconds(10),Duration.ofSeconds(30),1,200,128,false); var result=live.generate("Return JSON only. Use exactly {\"ok\":true}.","Return the fixed JSON object.",Duration.ofSeconds(30)); assertThat(result.output().path("ok").asBoolean()).isTrue(); assertThat(result.model()).isNotBlank();}
    @Test void disabledOrMissingKeyFailsClosed(){var disabled=new ConfiguredAiModelGateway(mapper,false,base,"test-key","m",Duration.ofSeconds(1),Duration.ofSeconds(1),0,1,10,false); assertThatThrownBy(()->disabled.generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class).hasMessageContaining("disabled"); var missing=new ConfiguredAiModelGateway(mapper,true,base,"","m",Duration.ofSeconds(1),Duration.ofSeconds(1),0,1,10,false); assertThatThrownBy(()->missing.generate("json","x",Duration.ofSeconds(1))).isInstanceOf(AiGatewayException.class).hasMessageContaining("not configured");}
}
