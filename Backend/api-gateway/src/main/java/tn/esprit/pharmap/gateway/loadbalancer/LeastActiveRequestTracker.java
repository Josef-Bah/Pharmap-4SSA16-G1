package tn.esprit.pharmap.gateway.loadbalancer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.stereotype.Component;

@Component
public class LeastActiveRequestTracker {

	private final Map<String, Integer> activeRequests = new HashMap<>();
	private final AtomicInteger tieBreaker = new AtomicInteger();

	public synchronized ServiceInstance acquire(List<ServiceInstance> instances) {
		if (instances.isEmpty()) {
			return null;
		}

		int minimumActive = instances.stream()
				.mapToInt(instance -> activeRequests.getOrDefault(key(instance), 0))
				.min()
				.orElse(0);
		List<ServiceInstance> leastActive = new ArrayList<>();
		for (ServiceInstance instance : instances) {
			if (activeRequests.getOrDefault(key(instance), 0) == minimumActive) {
				leastActive.add(instance);
			}
		}

		int selectedIndex = Math.floorMod(tieBreaker.getAndIncrement(), leastActive.size());
		ServiceInstance selected = leastActive.get(selectedIndex);
		activeRequests.merge(key(selected), 1, Integer::sum);
		return selected;
	}

	public synchronized void release(String instanceKey) {
		activeRequests.computeIfPresent(instanceKey, (key, active) -> Math.max(0, active - 1));
	}

	public synchronized int activeRequests(ServiceInstance instance) {
		return activeRequests.getOrDefault(key(instance), 0);
	}

	public static String key(ServiceInstance instance) {
		return key(instance.getHost(), instance.getPort());
	}

	public static String key(String host, int port) {
		return host + ":" + port;
	}
}
