package it.cinecore.palinsesto;

import it.cinecore.palinsesto.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PalinsestoServiceApplicationTests extends AbstractIntegrationTest {

	@Test
	void contextLoadsAndMigrationsApplied() {
		Integer applied = jdbcClient.sql("SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE")
				.query(Integer.class)
				.single();
		assertThat(applied).isGreaterThanOrEqualTo(3);
	}
}
