package tn.iit.recruithub.document.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MinioConfig {
    @Bean
    MinioClient minioClient(@Value("${recruithub.documents.endpoint}") String endpoint,
                            @Value("${recruithub.documents.access-key}") String accessKey,
                            @Value("${recruithub.documents.secret-key}") String secretKey,
                            @Value("${recruithub.documents.region}") String region) {
        return MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).region(region).build();
    }

    @Bean
    MinioClient minioPresignClient(@Value("${recruithub.documents.public-endpoint}") String endpoint,
                                   @Value("${recruithub.documents.access-key}") String accessKey,
                                   @Value("${recruithub.documents.secret-key}") String secretKey,
                                   @Value("${recruithub.documents.region}") String region) {
        return MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).region(region).build();
    }
}
