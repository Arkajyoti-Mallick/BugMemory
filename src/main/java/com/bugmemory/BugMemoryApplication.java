package com.bugmemory;

import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.entity.Solution;
import com.bugmemory.entity.Tag;
import com.bugmemory.entity.User;
import com.bugmemory.repository.ErrorRepository;
import com.bugmemory.repository.TagRepository;
import com.bugmemory.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootApplication
public class BugMemoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(BugMemoryApplication.class, args);
    }

    @Bean
    public CommandLineRunner seedInitialData(
            UserRepository userRepository,
            ErrorRepository errorRepository,
            TagRepository tagRepository,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transactionTemplate
    ) {
        return args -> transactionTemplate.executeWithoutResult(status -> {
            if (userRepository.count() > 0 || errorRepository.count() > 0) {
                return;
            }

            User demoUser = userRepository.save(new User(
                    "demo",
                    "demo@bugmemory.local",
                    passwordEncoder.encode("demo1234"),
                    "ROLE_USER"
            ));

            Tag jpaTag = tagRepository.save(new Tag("jpa"));
            Tag hibernateTag = tagRepository.save(new Tag("hibernate"));
            Tag springTag = tagRepository.save(new Tag("spring-boot"));
            Tag dockerTag = tagRepository.save(new Tag("docker"));
            Tag postgresTag = tagRepository.save(new Tag("postgresql"));

            ErrorRecord lazyInitError = new ErrorRecord();
            lazyInitError.setTitle("LazyInitializationException when serializing entity");
            lazyInitError.setErrorMessage("org.hibernate.LazyInitializationException: failed to lazily initialize a collection of role: could not initialize proxy - no Session");
            lazyInitError.setStackTrace("at org.hibernate.collection.spi.AbstractPersistentCollection.throwLazyInitializationException(AbstractPersistentCollection.java:635)");
            lazyInitError.setLanguage("Java");
            lazyInitError.setFramework("Spring Boot");
            lazyInitError.setEnvironment("Production");
            lazyInitError.setSeverity("HIGH");
            lazyInitError.setResolved(true);
            lazyInitError.setOccurrenceCount(4);
            lazyInitError.setCreatedBy(demoUser);
            lazyInitError.addTag(jpaTag);
            lazyInitError.addTag(hibernateTag);
            lazyInitError.addTag(springTag);

            Solution lazyFix = new Solution();
            lazyFix.setDescription("Map entities to DTOs inside a @Transactional(readOnly = true) service method or use JOIN FETCH in the repository query.");
            lazyFix.setRootCause("Lazy-loaded JPA collection accessed after Hibernate Session closed in controller serialization.");
            lazyFix.setCodeSnippet("@Transactional(readOnly = true)\npublic ErrorResponse getById(Long id) {\n    return ErrorResponse.from(repo.findDetailedById(id).orElseThrow());\n}");
            lazyFix.setVerified(true);
            lazyFix.setUpvotes(7);
            lazyFix.setAuthor(demoUser);
            lazyInitError.addSolution(lazyFix);
            errorRepository.save(lazyInitError);

            ErrorRecord connectionRefused = new ErrorRecord();
            connectionRefused.setTitle("PostgreSQL Connection Refused inside Docker container");
            connectionRefused.setErrorMessage("org.postgresql.util.PSQLException: Connection to localhost:5432 refused. Check that the hostname and port are correct.");
            connectionRefused.setStackTrace("at org.postgresql.core.v3.ConnectionFactoryImpl.openConnectionImpl(ConnectionFactoryImpl.java:342)");
            connectionRefused.setLanguage("Java");
            connectionRefused.setFramework("Spring Boot");
            connectionRefused.setEnvironment("Docker");
            connectionRefused.setSeverity("CRITICAL");
            connectionRefused.setResolved(true);
            connectionRefused.setOccurrenceCount(6);
            connectionRefused.setCreatedBy(demoUser);
            connectionRefused.addTag(dockerTag);
            connectionRefused.addTag(postgresTag);
            connectionRefused.addTag(springTag);

            Solution dockerFix = new Solution();
            dockerFix.setDescription("Use the Docker Compose service name (e.g., jdbc:postgresql://db:5432/bugmemory) instead of localhost inside container networking.");
            dockerFix.setRootCause("Inside a Docker container, localhost refers to the container itself rather than the host or sibling database container.");
            dockerFix.setCodeSnippet("SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/bugmemory");
            dockerFix.setVerified(true);
            dockerFix.setUpvotes(11);
            dockerFix.setAuthor(demoUser);
            connectionRefused.addSolution(dockerFix);
            errorRepository.save(connectionRefused);
        });
    }
}
