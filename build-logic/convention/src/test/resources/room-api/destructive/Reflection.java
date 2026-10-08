package fixture;

class Reflection {
    Object call(Object builder) throws Exception {
        return builder.getClass()
            .getMethod("fallbackToDestructiveMigration", boolean.class).invoke(builder, true);
    }
}
