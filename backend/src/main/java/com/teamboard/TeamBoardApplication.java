package com.teamboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * TeamBoard entry point.
 *
 * <p>{@link UserDetailsServiceAutoConfiguration} is excluded so Spring Boot never creates its
 * in-memory default user with a generated password: every principal must come from our own
 * authentication providers.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class TeamBoardApplication {

  public static void main(String[] args) {
    SpringApplication.run(TeamBoardApplication.class, args);
  }
}
