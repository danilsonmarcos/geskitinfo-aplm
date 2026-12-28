package ao.isptec.geskitinfo

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest(properties = ["spring.datasource.url=jdbc:h2:mem:contexto"])
class GeskitinfoApplicationTests {

	@Test
	fun contextLoads() {
	}

}
