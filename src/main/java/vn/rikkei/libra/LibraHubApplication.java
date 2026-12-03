package vn.rikkei.libra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LibraHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(LibraHubApplication.class, args);
    }
}
