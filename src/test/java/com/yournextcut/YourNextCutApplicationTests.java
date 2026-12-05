package com.yournextcut;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.stat.scheduler.enabled=false")
class YourNextCutApplicationTests {

	@Test
	void contextLoads() {
	}

}
