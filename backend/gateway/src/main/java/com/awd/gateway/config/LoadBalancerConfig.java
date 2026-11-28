package com.awd.gateway.config;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Partie 3 - Question 3 : une strategie de load balancing PAR service.
 *
 * Seul le service "candidat" utilise CandidatLoadBalancerConfig (Random).
 * Les autres services (ex. "job") gardent la strategie par defaut (Round Robin).
 *
 * Active uniquement avec le profil "random" : sans lui, Candidat reste en Round Robin (defaut),
 * ce qui permet de capturer d'abord la Question 2.b, puis la Question 3 (run-gateway-random.bat).
 */
@Configuration
@Profile("random")
@LoadBalancerClient(name = "candidat", configuration = CandidatLoadBalancerConfig.class)
public class LoadBalancerConfig {
}
