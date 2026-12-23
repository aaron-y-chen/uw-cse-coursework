package dslabs.atmostonce;

import dslabs.framework.Address;
import dslabs.framework.Application;
import dslabs.framework.Command;
import dslabs.framework.Result;
import java.util.HashMap;
import java.util.Map;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

@EqualsAndHashCode
@ToString
@RequiredArgsConstructor
public final class AMOApplication<T extends Application> implements Application {
  @Getter @NonNull private final T application;

  // Your code here...
  private Address address;
  private AMOResult amoResult;
  private final Map<Address, AMOResult> map = new HashMap<>();

  public Map<Address, AMOResult> snapshotResults() {
    return new HashMap<>(map);
  }

  public AMOResult cachedResult(AMOCommand command) {
    AMOResult result = map.get(command.address());
    return result != null && result.sequenceNum() >= command.sequenceNum() ? result : null;
  }

  /** Remember a distributed transaction whose writes were applied by its participants. */
  public void recordResult(AMOCommand command, AMOResult result) {
    if (cachedResult(command) == null) {
      map.put(command.address(), result);
    }
  }

  public static <T extends Application> AMOApplication<T> fromSnapshot(
      T application, Map<Address, AMOResult> results) {
    AMOApplication<T> restored = new AMOApplication<>(application);
    restored.map.putAll(results);
    return restored;
  }

  @Override
  public AMOResult execute(Command command) {
    if (!(command instanceof AMOCommand)) {
      throw new IllegalArgumentException();
    }

    AMOCommand amoCommand = (AMOCommand) command;

    // Your code here...
    if (alreadyExecuted(amoCommand)) {
      AMOResult result = map.get(amoCommand.address());
      return result;
    }

    Result result = application.execute(amoCommand.command());
    AMOResult amoResultLocal = new AMOResult(result, amoCommand.sequenceNum());
    map.put(amoCommand.address(), amoResultLocal);
    return amoResultLocal;
  }

  public Result executeReadOnly(Command command) {
    if (!command.readOnly()) {
      throw new IllegalArgumentException();
    }

    if (command instanceof AMOCommand) {
      return execute(command);
    }

    return application.execute(command);
  }

  public boolean alreadyExecuted(AMOCommand amoCommand) {
    // Your code here...
    AMOResult amoResult = map.get(amoCommand.address());
    if (amoResult == null) {
      return false;
    }

    if (amoResult.sequenceNum() >= amoCommand.sequenceNum()) {
      return true;
    }
    return false;
  }
}
