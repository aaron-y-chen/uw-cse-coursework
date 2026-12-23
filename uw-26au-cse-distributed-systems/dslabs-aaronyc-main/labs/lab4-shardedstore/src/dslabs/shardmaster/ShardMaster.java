package dslabs.shardmaster;

import dslabs.framework.Address;
import dslabs.framework.Application;
import dslabs.framework.Command;
import dslabs.framework.Result;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.apache.commons.lang3.tuple.Pair;

@ToString
@EqualsAndHashCode
public final class ShardMaster implements Application {
  public static final int INITIAL_CONFIG_NUM = 0;

  private final int numShards;

  // Your code here...
  private final List<ShardConfig> configs = new ArrayList<>();

  public ShardMaster(int numShards) {
    this.numShards = numShards;
  }

  public interface ShardMasterCommand extends Command {}

  @Data
  public static final class Join implements ShardMasterCommand {
    private final int groupId;
    private final Set<Address> servers;
  }

  @Data
  public static final class Leave implements ShardMasterCommand {
    private final int groupId;
  }

  @Data
  public static final class Move implements ShardMasterCommand {
    private final int groupId;
    private final int shardNum;
  }

  @Data
  public static final class Query implements ShardMasterCommand {
    private final int configNum;

    @Override
    public boolean readOnly() {
      return true;
    }
  }

  public interface ShardMasterResult extends Result {}

  @Data
  public static final class Ok implements ShardMasterResult {}

  @Data
  public static final class Error implements ShardMasterResult {}

  @Data
  public static final class ShardConfig implements ShardMasterResult {
    private final int configNum;

    // groupId -> <group members, shard numbers>
    private final Map<Integer, Pair<Set<Address>, Set<Integer>>> groupInfo;
  }

  @Override
  public Result execute(Command command) {
    if (command instanceof Join) {
      Join join = (Join) command;

      // Your code here...
      if (configs.isEmpty() || configs.get(configs.size() - 1).groupInfo().isEmpty()) {
        Set<Integer> shards = new HashSet<>();
        for (int shard = 1; shard <= numShards; shard++) {
          shards.add(shard);
        }

        Map<Integer, Pair<Set<Address>, Set<Integer>>> groupInfo = new HashMap<>();

        groupInfo.put(join.groupId(), Pair.of(new HashSet<>(join.servers()), shards));

        ShardConfig config = new ShardConfig(INITIAL_CONFIG_NUM + configs.size(), groupInfo);

        configs.add(config);

        return new Ok();
      } else {
        ShardConfig latest = configs.get(configs.size() - 1);

        if (latest.groupInfo().containsKey(join.groupId())) {
          return new Error();
        }

        // snapshot the old config
        Map<Integer, Pair<Set<Address>, Set<Integer>>> groupInfo = new TreeMap<>();

        for (var entry : latest.groupInfo().entrySet()) {
          groupInfo.put(
              entry.getKey(),
              Pair.of(
                  new HashSet<>(entry.getValue().getLeft()),
                  new HashSet<>(entry.getValue().getRight())));
        }

        // add new group
        groupInfo.put(
            join.groupId(), Pair.of(new HashSet<>(join.servers()), new HashSet<Integer>()));

        // move shard from most shards group to least shards group
        while (true) {
          int minGroup = groupInfo.keySet().iterator().next();
          int maxGroup = minGroup;

          for (int groupId : groupInfo.keySet()) {
            int count = groupInfo.get(groupId).getRight().size();

            if (count < groupInfo.get(minGroup).getRight().size()) {
              minGroup = groupId;
            }

            if (count > groupInfo.get(maxGroup).getRight().size()) {
              maxGroup = groupId;
            }
          }

          Set<Integer> minShards = groupInfo.get(minGroup).getRight();
          Set<Integer> maxShards = groupInfo.get(maxGroup).getRight();

          // it's balance if max - min = 1 or 0
          if (maxShards.size() - minShards.size() <= 1) {
            break;
          }

          // choose min number of shard to keep it stable
          // e.g. {1, 2, 3, 4} we would choose shard 1 for every servers
          int shard = Collections.min(maxShards);
          maxShards.remove(shard);
          minShards.add(shard);
        }

        configs.add(new ShardConfig(latest.configNum() + 1, groupInfo));

        return new Ok();
      }
    }

    if (command instanceof Leave) {
      Leave leave = (Leave) command;

      // Your code here...
      if (configs.isEmpty()) {
        return new Error();
      }

      ShardConfig latest = configs.get(configs.size() - 1);

      if (!latest.groupInfo().containsKey(leave.groupId())) {
        return new Error();
      }

      // make a snapshot
      Map<Integer, Pair<Set<Address>, Set<Integer>>> groupInfo = new TreeMap<>();

      for (var entry : latest.groupInfo().entrySet()) {
        groupInfo.put(
            entry.getKey(),
            Pair.of(
                new HashSet<>(entry.getValue().getLeft()),
                new HashSet<>(entry.getValue().getRight())));
      }

      // remove group and re-distributed shards
      Set<Integer> unassigned = groupInfo.remove(leave.groupId()).getRight();

      if (!groupInfo.isEmpty()) {
        // put shards to the group with least shard number
        while (!unassigned.isEmpty()) {
          int minGroup = groupInfo.keySet().iterator().next();

          for (int groupId : groupInfo.keySet()) {
            if (groupInfo.get(groupId).getRight().size()
                < groupInfo.get(minGroup).getRight().size()) {
              minGroup = groupId;
            }
          }

          int shard = Collections.min(unassigned);
          unassigned.remove(shard);
          groupInfo.get(minGroup).getRight().add(shard);
        }
      }

      // balance
      while (true) {
        int minGroup = groupInfo.keySet().iterator().next();
        int maxGroup = minGroup;

        for (int groupId : groupInfo.keySet()) {
          int count = groupInfo.get(groupId).getRight().size();

          if (count < groupInfo.get(minGroup).getRight().size()) {
            minGroup = groupId;
          }

          if (count > groupInfo.get(maxGroup).getRight().size()) {
            maxGroup = groupId;
          }
        }

        Set<Integer> minShards = groupInfo.get(minGroup).getRight();
        Set<Integer> maxShards = groupInfo.get(maxGroup).getRight();

        if (maxShards.size() - minShards.size() <= 1) {
          break;
        }

        int shard = Collections.min(maxShards);
        maxShards.remove(shard);
        minShards.add(shard);
      }

      configs.add(new ShardConfig(latest.configNum() + 1, groupInfo));

      return new Ok();
    }

    if (command instanceof Move) {
      Move move = (Move) command;

      // Your code here...
      if (configs.isEmpty()) {
        return new Error();
      }

      ShardConfig latest = configs.get(configs.size() - 1);
      int targetGroup = move.groupId();
      int shard = move.shardNum();

      if (!latest.groupInfo().containsKey(targetGroup) || shard < 1 || shard > numShards) {
        return new Error();
      }

      if (latest.groupInfo().get(targetGroup).getRight().contains(shard)) {
        return new Error();
      }

      // make snapshot
      Map<Integer, Pair<Set<Address>, Set<Integer>>> groupInfo = new TreeMap<>();

      for (var entry : latest.groupInfo().entrySet()) {
        groupInfo.put(
            entry.getKey(),
            Pair.of(
                new HashSet<>(entry.getValue().getLeft()),
                new HashSet<>(entry.getValue().getRight())));
      }

      // remove shards from the original group
      for (var group : groupInfo.values()) {
        if (group.getRight().remove(shard)) {
          break;
        }
      }

      // add shards to the target group
      groupInfo.get(targetGroup).getRight().add(shard);

      configs.add(new ShardConfig(latest.configNum() + 1, groupInfo));

      return new Ok();
    }

    if (command instanceof Query) {
      Query query = (Query) command;

      // Your code here...
      if (configs.isEmpty()) {
        return new Error();
      }

      int configNum = query.configNum;

      if (configNum == -1 || configNum >= configs.size()) {
        return configs.get(configs.size() - 1);
      }

      return configs.get(configNum);
    }

    throw new IllegalArgumentException();
  }
}
