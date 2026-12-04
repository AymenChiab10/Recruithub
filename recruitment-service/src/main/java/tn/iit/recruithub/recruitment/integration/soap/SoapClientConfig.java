package tn.iit.recruithub.recruitment.integration.soap;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;
import tn.iit.recruithub.recruitment.integration.ClientCredentialsTokenProvider;
import java.io.IOException;
import java.net.HttpURLConnection;

import java.time.Duration;

@Configuration
public class SoapClientConfig {
    @Bean
    public Jaxb2Marshaller diplomaMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setClassesToBeBound(VerifyDiplomaRequest.class, VerifyDiplomaResponse.class);
        return marshaller;
    }

    @Bean
    public WebServiceTemplate diplomaWebServiceTemplate(Jaxb2Marshaller diplomaMarshaller,
                                                        ClientCredentialsTokenProvider tokenProvider,
                                                        TraceSoapClientInterceptor traceInterceptor) {
        HttpUrlConnectionMessageSender messageSender = new HttpUrlConnectionMessageSender() {
            @Override
            protected void prepareConnection(HttpURLConnection connection) throws IOException {
                super.prepareConnection(connection);
                connection.setRequestProperty("Authorization", "Bearer " + tokenProvider.accessToken());
            }
        };
        messageSender.setConnectionTimeout(Duration.ofSeconds(3));
        messageSender.setReadTimeout(Duration.ofSeconds(3));

        WebServiceTemplate template = new WebServiceTemplate(diplomaMarshaller);
        template.setMessageSender(messageSender);
        template.setInterceptors(new org.springframework.ws.client.support.interceptor.ClientInterceptor[]{traceInterceptor});
        return template;
    }
}
