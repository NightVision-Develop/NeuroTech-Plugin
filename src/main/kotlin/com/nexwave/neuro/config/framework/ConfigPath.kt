package com.nexwave.neuro.config.framework

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class ConfigPath(val value: String)