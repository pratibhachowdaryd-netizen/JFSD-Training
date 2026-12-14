package com.ridehailing.api.config;

import com.ridehailing.app.ChennaiWorld;
import com.ridehailing.exception.CaptainNotEligibleException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RideEngineConfig {

    @Bean
    public ChennaiWorld chennaiWorld() throws CaptainNotEligibleException {
        ChennaiWorld world = new ChennaiWorld();
        world.seedDefaultWorld();
        return world;
    }
}
