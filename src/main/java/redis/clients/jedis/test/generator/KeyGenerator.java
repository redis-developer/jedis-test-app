package redis.clients.jedis.test.generator;

public interface KeyGenerator {

    default String nextKey() {
        return "key";
    }

}
