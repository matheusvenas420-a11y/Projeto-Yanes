package com.yanes;

import com.google.cloud.firestore.Firestore;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class YanesApplicationTests {

	@MockitoBean
	private Firestore firestore;

	@Test
	void contextLoads() {
	}

}
