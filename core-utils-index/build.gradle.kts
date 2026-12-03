plugins {
    id("cu.library-conventions")
}

description = "The @CuUtility annotation and its annotation processor: an index of utility classes whose static methods th-tool templates call through the single variable 'cu'"

// no dependencies: the annotation processor runs inside javac and uses only the JDK
