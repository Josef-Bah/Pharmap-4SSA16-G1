package tn.esprit.pharmap.gateway.loadbalancer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;

class LeastActiveRequestTrackerTests {

	@Test
	void selectsLeastActiveInstanceAndReleasesCompletedRequests() {
		LeastActiveRequestTracker tracker = new LeastActiveRequestTracker();
		ServiceInstance first = instance("pharmacy:8081", 8081);
		ServiceInstance second = instance("pharmacy:8087", 8087);

		assertSame(first, tracker.acquire(List.of(first, second)));
		assertSame(second, tracker.acquire(List.of(first, second)));
		assertSame(first, tracker.acquire(List.of(first, second)));
		assertEquals(2, tracker.activeRequests(first));
		assertEquals(1, tracker.activeRequests(second));

		tracker.release(LeastActiveRequestTracker.key(first));

		assertSame(second, tracker.acquire(List.of(first, second)));
		assertEquals(1, tracker.activeRequests(first));
		assertEquals(2, tracker.activeRequests(second));
	}

	private ServiceInstance instance(String id, int port) {
		return new DefaultServiceInstance(id, "pharmacy-service", "localhost", port, false);
	}
}
