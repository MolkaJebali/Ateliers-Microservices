package com.awd.gateway.config;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Configuration du load balancer du service "candidat" : algorithme Random.
 *
 * ATTENTION : cette classe ne doit PAS porter @Configuration. Sinon, elle serait detectee par le
 * scan de composants de l'application principale et s'appliquerait a TOUS les services
 * (alors que l'enonce demande Random "uniquement" pour Candidat). Elle n'est referencee que par
 * @LoadBalancerClient (voir LoadBalancerConfig), qui en fait le contexte propre a "candidat".
 */
public class CandidatLoadBalancerConfig {

    @Bean
    public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(Environment environment,
                                                                   LoadBalancerClientFactory factory) {
        String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(factory.getLazyProvider(name, ServiceInstanceListSupplier.class), name);
    }
}
