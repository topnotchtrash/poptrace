/**
 * Core domain: tasks, stacks, push/pop rules, time accounting.
 *
 * <p>HIGH RISK. Everything in this package is covered by TDD and by PIT mutation testing
 * (see pom.xml, pit.mutationThreshold). Keep it free of Spring, JPA and web types so it can
 * be unit-tested without a container.
 */
package dev.poptrace.domain;
