package io.scannerlib.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares annotation types to be indexed by ScannerLib.
 *
 * <p>Place this on any class in a mod. The declaration is global: ScannerLib
 * indexes usages of the declared annotations from <b>all</b> loaded mods.</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ScanAnnotations {
    Class<? extends java.lang.annotation.Annotation>[] value();

    /**
     * Class-name prefixes to scan. Empty means no include restriction.
     * A package name matches the package and its subpackages; a full class name
     * matches that class and its nested classes.
     */
    String[] include() default {};

    /**
     * Class-name prefixes to skip. Excludes take priority over includes.
     */
    String[] exclude() default {};
}
