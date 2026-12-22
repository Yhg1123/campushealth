// 【后端】【智能候诊】封装模型服务的 HTTP 通信，业务提示和回复处理见 AiService。
package cn.campushealth;

import java.net.http.HttpClient;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.Locale;
import javax.net.ssl.*;
import org.slf4j.LoggerFactory;

/** Uses existing OS trust anchors without changing the machine or relaxing TLS checks. */
final class AiHttpClient {
    private AiHttpClient(){}
    static HttpClient create(){
        var builder=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10));
        var parameters=new SSLParameters();parameters.setEndpointIdentificationAlgorithm("HTTPS");builder.sslParameters(parameters);
        if(!System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows") || System.getProperty("javax.net.ssl.trustStore")!=null)return builder.build();
        try{
            var combined=KeyStore.getInstance(KeyStore.getDefaultType());combined.load(null,null);
            var defaults=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());defaults.init((KeyStore)null);
            int index=0;for(var manager:defaults.getTrustManagers())if(manager instanceof X509TrustManager x509)for(var certificate:x509.getAcceptedIssuers())combined.setCertificateEntry("jdk-"+index++,certificate);
            int added=0;
            for(String type:new String[]{"Windows-ROOT","Windows-ROOT-LOCALMACHINE"}){
                try{
                    var store=KeyStore.getInstance(type);store.load(null,null);var aliases=store.aliases();
                    while(aliases.hasMoreElements()){
                        var certificate=store.getCertificate(aliases.nextElement());
                        if(certificate instanceof X509Certificate){combined.setCertificateEntry("os-"+added++,certificate);}
                    }
                }catch(java.security.KeyStoreException ignored){/* Some JDKs expose only the current-user root store. */}
            }
            if(added>0){
                var managers=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());managers.init(combined);
                var context=SSLContext.getInstance("TLS");context.init(null,managers.getTrustManagers(),null);builder.sslContext(context);
            }
        }catch(Exception e){
            LoggerFactory.getLogger(AiHttpClient.class).warn("OS trust store unavailable; retaining default TLS verification ({})",e.getClass().getSimpleName());
        }
        return builder.build();
    }
}
