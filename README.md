# Jedis Test App Runner

A workload runner for testing Jedis client workloads against Redis.

## Build

1. Install JDK 17+ and maven
2. Build:
```
mvn package
```

## Usage
Basic usage with specified runner configuration file and custom log directory:
```sh
java -jar target/jedis-test-app.jar --runner.config=runner-config.yaml --logging.file.path=logs
```
### Override Configuration Properties
Properties defined in `runner-config.yaml` can be overridden from the command line using the following syntax:
```sh
--<property-path>=<value>
```

#### Example
 ```sh
 java -jar target/jedis-test-app.jar --runner.config=runner-config.yaml --logging.file.path=logs --runner.test.workload.type=redis_commands --runner.test.workload.options.getSetRatio=0.3
 ```
 In this example:
 - `--runner.test.workload.type=get_set`: Overrides the workload type to `get_set`.
 - `--runner.test.workload.options.getSetRatio=0.3`: Overrides the `getSetRatio` option for the `get_set` workload.