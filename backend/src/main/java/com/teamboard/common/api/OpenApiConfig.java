package com.teamboard.common.api;

import com.teamboard.common.web.ClientContext;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;

/**
 * The OpenAPI document (served only where springdoc is enabled: {@code dev}, {@code test}). The
 * frontend generates its API types from it (see {@code OpenApiContractIT}).
 *
 * <p>Arguments filled in by the server rather than the client ({@link ClientContext}, the CSRF
 * token, the authenticated principal) are hidden, so the document lists only what a client really
 * sends. Response records are described exactly: every component is required (always present), and
 * only those annotated {@link Nullable} may be {@code null}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class OpenApiConfig {

  static final String BEARER = "bearer";
  static final String API_KEY = "apiKey";
  private static final String NULL_TYPE = "null";

  static {
    SpringDocUtils.getConfig()
        .addRequestWrapperToIgnore(ClientContext.class, CsrfToken.class)
        .addAnnotationsToIgnore(AuthenticationPrincipal.class);
  }

  @Bean
  public OpenAPI teamBoardOpenApi() {
    return new OpenAPI()
        .info(new Info().title("TeamBoard API").version("v1"))
        .components(
            new Components()
                .addSecuritySchemes(
                    BEARER,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT"))
                .addSecuritySchemes(
                    API_KEY,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name("X-API-Key")))
        .addSecurityItem(new SecurityRequirement().addList(BEARER))
        .addSecurityItem(new SecurityRequirement().addList(API_KEY));
  }

  /** Without this the generated client would type every response field as optional. */
  @Bean
  public OpenApiCustomizer responseRecordsAreExact() {
    return openApi -> {
      @SuppressWarnings("rawtypes") // swagger-models exposes a raw map of schemas.
      Map<String, Schema> schemas = openApi.getComponents().getSchemas();
      for (Class<?> record : ResponseRecords.find()) {
        schemas.forEach((name, schema) -> {
          if (describes(record, name)) {
            describe(record, schema);
          }
        });
      }
    };
  }

  /** {@code PageResponse<T>} is rendered once per {@code T}: {@code PageResponseTaskResponse}. */
  private static boolean describes(Class<?> record, String schemaName) {
    String name = record.getSimpleName();
    return schemaName.equals(name)
        || record.getTypeParameters().length > 0 && schemaName.startsWith(name);
  }

  /** A subtype of a sealed response interface is rendered as {@code allOf: [parent, own]}. */
  private static void describe(Class<?> record, Schema<?> rendered) {
    Schema<?> schema = ownPart(rendered);
    if (schema.getProperties() == null) {
      return;
    }
    List<String> required = new ArrayList<>();
    for (RecordComponent component : record.getRecordComponents()) {
      Schema<?> property = schema.getProperties().get(component.getName());
      if (property == null) {
        continue;
      }
      // Always present in the JSON (Jackson writes nulls), so required even when nullable.
      required.add(component.getName());
      if (isNullable(record, component)) {
        property.addType(NULL_TYPE);
      }
    }
    schema.setRequired(required);
  }

  private static Schema<?> ownPart(Schema<?> schema) {
    if (schema.getProperties() != null || schema.getAllOf() == null) {
      return schema;
    }
    return schema.getAllOf().stream()
        .filter(part -> part.getProperties() != null)
        .findFirst()
        .orElse(schema);
  }

  private static boolean isNullable(Class<?> record, RecordComponent component) {
    try {
      return record.getDeclaredField(component.getName()).isAnnotationPresent(Nullable.class);
    } catch (NoSuchFieldException impossibleForARecord) {
      throw new IllegalStateException(impossibleForARecord);
    }
  }
}
