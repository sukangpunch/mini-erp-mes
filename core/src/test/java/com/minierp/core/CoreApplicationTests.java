package com.minierp.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CoreApplicationTests {

	@Autowired
	DualMapper dualMapper;

	@Test
	void contextLoads() {
	}

	@Test
	void MyBatis로_DB에_질의한다() {
		assertThat(dualMapper.selectOne()).isEqualTo(1);
		assertThat(dualMapper.selectDatabaseVersion()).startsWith("23.26");
	}

}
