package com.teamboard.seed.infrastructure;

import com.teamboard.auth.application.PasswordHasher;
import com.teamboard.comment.application.CommentRepository;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.membership.application.MembershipRegistry;
import com.teamboard.org.application.OrganizationService;
import com.teamboard.project.application.ProjectRepository;
import com.teamboard.seed.application.DemoAccountSeeder;
import com.teamboard.seed.application.DemoContentSeeder;
import com.teamboard.seed.application.DemoDataProperties;
import com.teamboard.seed.application.DemoDataSeeder;
import com.teamboard.seed.application.DemoOrganizationSeeder;
import com.teamboard.task.application.TaskRepository;
import com.teamboard.user.application.UserRepository;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Wires the demo-data seeder, and only in the {@code dev} profile with {@code
 * teamboard.seed.enabled=true}. In every other profile none of these beans exist.
 */
@Configuration(proxyBeanMethods = false)
@Profile("dev")
@ConditionalOnProperty(name = "teamboard.seed.enabled", havingValue = "true")
public class DemoDataConfig {

  @Bean
  DemoAccountSeeder demoAccountSeeder(
      UserRepository users,
      PasswordHasher hasher,
      TransactionOperations transactions,
      IdGenerator ids,
      Clock clock,
      DemoDataProperties properties) {
    return new DemoAccountSeeder(users, hasher, transactions, ids, clock, properties);
  }

  @Bean
  DemoOrganizationSeeder demoOrganizationSeeder(
      OrganizationService organizations,
      MembershipRegistry memberships,
      TransactionOperations transactions) {
    return new DemoOrganizationSeeder(organizations, memberships, transactions);
  }

  @Bean
  DemoContentSeeder demoContentSeeder(
      ProjectRepository projects,
      TaskRepository tasks,
      CommentRepository comments,
      TransactionOperations transactions,
      IdGenerator ids,
      Clock clock) {
    return new DemoContentSeeder(projects, tasks, comments, transactions, ids, clock);
  }

  @Bean
  DemoDataSeeder demoDataSeeder(
      DemoAccountSeeder accounts,
      DemoOrganizationSeeder organizations,
      DemoContentSeeder content,
      @Value("${spring.datasource.url}") String url,
      @Value("${spring.flyway.user}") String ownerUser,
      @Value("${spring.flyway.password}") String ownerPassword) {
    return new DemoDataSeeder(
        accounts,
        organizations,
        content,
        new OwnerJdbcSuperAdminGrant(url, ownerUser, ownerPassword));
  }
}
