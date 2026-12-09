package com.jafethsoft.treasury.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.lang.reflect.Proxy;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Pruebas unitarias del adaptador JDBC de {@code caja_menor}: escape estricto de patrones
 * {@code ILIKE ... ESCAPE '\'} y validacion de parametros en {@code markAsAnnulled}.
 */
class JdbcEgresoRepositoryAdapterTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 27, 15, 0, 0, 0, ZoneOffset.ofHours(-5));

    @Test
    void escapeLikePatternShouldEscapeBackslashPercentAndUnderscoreInStrictOrder() {
        assertThat(JdbcEgresoRepositoryAdapter.escapeLikePattern("PAPELERIA CENTRAL"))
                .isEqualTo("PAPELERIA CENTRAL");
        assertThat(JdbcEgresoRepositoryAdapter.escapeLikePattern("a\\b"))
                .isEqualTo("a\\\\b");
        assertThat(JdbcEgresoRepositoryAdapter.escapeLikePattern("100%"))
                .isEqualTo("100\\%");
        assertThat(JdbcEgresoRepositoryAdapter.escapeLikePattern("caja_menor"))
                .isEqualTo("caja\\_menor");
        assertThat(JdbcEgresoRepositoryAdapter.escapeLikePattern("100%_test\\ok"))
                .isEqualTo("100\\%\\_test\\\\ok");
        assertThat(JdbcEgresoRepositoryAdapter.escapeLikePattern("\\_%\\"))
                .isEqualTo("\\\\\\_\\%\\\\");
    }

    @Test
    void escapeLikePatternShouldRejectNull() {
        assertThatThrownBy(() -> JdbcEgresoRepositoryAdapter.escapeLikePattern(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void markAsAnnulledShouldValidateParametersBeforeTouchingDatabase() {
        AtomicBoolean jdbcInvoked = new AtomicBoolean(false);
        JdbcClient failOnInvokeClient = (JdbcClient) Proxy.newProxyInstance(
                JdbcClient.class.getClassLoader(),
                new Class<?>[]{JdbcClient.class},
                (proxy, method, args) -> {
                    jdbcInvoked.set(true);
                    throw new AssertionError("No debio invocarse JdbcClient: " + method.getName());
                });
        JdbcEgresoRepositoryAdapter adapter = new JdbcEgresoRepositoryAdapter(failOnInvokeClient);

        assertThatThrownBy(() -> adapter.markAsAnnulled(0L, 1L, NOW, "Motivo valido"))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("id");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 0L, NOW, "Motivo valido"))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("anuladoPor");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, null, "Motivo valido"))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("anuladoEn");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, NOW, "   "))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivoAnulacion");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, NOW, "1234"))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivoAnulacion");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, NOW, "  1234  "))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivoAnulacion");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, NOW, "\u3000".repeat(5)))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivoAnulacion");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, NOW, "Motivo con\nsalto"))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivoAnulacion");

        assertThatThrownBy(() -> adapter.markAsAnnulled(1L, 1L, NOW, "M".repeat(501)))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivoAnulacion");

        assertThat(jdbcInvoked.get()).isFalse();
    }

    @Test
    void computeTotalPagesShouldHandleBoundariesAndLongMaxValueWithoutOverflow() {
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(0L, 20)).isZero();
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(1L, 20)).isEqualTo(1);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(20L, 20)).isEqualTo(1);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(21L, 20)).isEqualTo(2);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(100L, 100)).isEqualTo(1);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(101L, 100)).isEqualTo(2);

        // QA-E4-04: sin overflow de suma cerca de Long.MAX_VALUE y saturacion segura a Integer.MAX_VALUE
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(Long.MAX_VALUE, 100))
                .isEqualTo(Integer.MAX_VALUE);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages(Long.MAX_VALUE, 1))
                .isEqualTo(Integer.MAX_VALUE);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages((long) Integer.MAX_VALUE * 20L, 20))
                .isEqualTo(Integer.MAX_VALUE);
        assertThat(JdbcEgresoRepositoryAdapter.computeTotalPages((long) Integer.MAX_VALUE * 20L + 1L, 20))
                .isEqualTo(Integer.MAX_VALUE);

        assertThatThrownBy(() -> JdbcEgresoRepositoryAdapter.computeTotalPages(-1L, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> JdbcEgresoRepositoryAdapter.computeTotalPages(10L, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
