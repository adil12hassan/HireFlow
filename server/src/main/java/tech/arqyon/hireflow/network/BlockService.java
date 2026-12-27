package tech.arqyon.hireflow.network;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.NetworkDtos.BlockResponse;
import tech.arqyon.hireflow.network.NetworkDtos.ProfileSummary;

/**
 * Blocks. Blocking also removes any connection between the pair and
 * deletes follows both ways, in the same transaction. Idempotent:
 * 201 first time, 200 when already blocked.
 */
@Service
public class BlockService {

    /** A block plus whether this call created it. */
    public record BlockResult(BlockResponse block, boolean created) {
    }

    private final BlockRepository blocks;
    private final ConnectionRepository connections;
    private final FollowService follows;
    private final ProfileRepository profiles;

    public BlockService(BlockRepository blocks,
                        ConnectionRepository connections,
                        FollowService follows,
                        ProfileRepository profiles) {
        this.blocks = blocks;
        this.connections = connections;
        this.follows = follows;
        this.profiles = profiles;
    }

    @Transactional
    public BlockResult block(UUID userId, UUID profileId) {
        if (userId.equals(profileId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "self_block",
                "You cannot block yourself.");
        }
        NetworkSupport.requireProfile(profiles, userId);
        NetworkSupport.requireTargetProfile(profiles, profileId);
        boolean created = !blocks
            .existsByIdBlockerIdAndIdBlockedId(userId, profileId);
        if (created) {
            blocks.save(new Block(userId, profileId));
        }
        connections.findPair(userId, profileId).ifPresent(connection -> {
            connection.setStatus("removed");
            connection.setRespondedAt(Instant.now());
            connections.save(connection);
        });
        follows.deleteBetweenProfiles(userId, profileId);
        return new BlockResult(new BlockResponse(profileId, true), created);
    }

    @Transactional
    public void unblock(UUID userId, UUID profileId) {
        NetworkSupport.requireProfile(profiles, userId);
        blocks.findById(new Block.Id(userId, profileId))
            .ifPresent(blocks::delete);
    }

    @Transactional(readOnly = true)
    public List<ProfileSummary> myBlocks(UUID userId) {
        NetworkSupport.requireProfile(profiles, userId);
        return blocks.findByIdBlockerIdOrderByCreatedAtDesc(userId)
            .stream()
            .flatMap(block -> profiles
                .findById(block.getId().getBlockedId())
                .filter(p -> p.getDeletedAt() == null)
                .map(ProfileSummary::from).stream())
            .toList();
    }
}
