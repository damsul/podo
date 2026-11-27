package com.podo.domain.payroom.service;

import com.podo.domain.payroom.dto.request.PayRoomCreateRequest;
import com.podo.domain.user.entity.User;
import com.podo.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 목록·상세 화면의 쿼리 수가 데이터 개수와 상관없이 일정한지 확인한다 (N+1 회귀 방지)
 * - Hibernate statistics로 실행된 SQL 수를 센다
 * - 측정 직전에 영속성 컨텍스트를 비워 실제 화면 요청처럼 DB에서 새로 읽게 한다
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional
class PayRoomQueryCountTest {

    @Autowired
    private PayRoomService payRoomService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager em;

    @Autowired
    private EntityManagerFactory emf;

    private Statistics statistics;
    private User me;
    private int seq = 0;

    @BeforeEach
    void setUp() {
        statistics = emf.unwrap(SessionFactory.class).getStatistics();
        me = saveUser("me");
    }

    @Test
    @DisplayName("홈 화면 내 방 목록: 방이 3개든 10개든 쿼리 수가 같다")
    void findMyRooms_queryCountDoesNotGrowWithRooms() {
        joinRoomsOwnedByOthers(3);
        long withThreeRooms = countQueries(() -> payRoomService.findMyRooms(me.getId()));

        joinRoomsOwnedByOthers(7);
        long withTenRooms = countQueries(() -> payRoomService.findMyRooms(me.getId()));

        System.out.printf("[쿼리 수] 내 방 목록 - 방 3개: %d, 방 10개: %d%n", withThreeRooms, withTenRooms);
        assertThat(withTenRooms).isEqualTo(withThreeRooms);
    }

    @Test
    @DisplayName("관리자 방 상세: 멤버가 3명이든 10명이든 쿼리 수가 같다")
    void getDetailForAdmin_queryCountDoesNotGrowWithMembers() {
        User owner = saveUser("owner");
        Long roomId = payRoomService.create(owner.getId(), room("멤버 많은 방")).getId();

        addMembers(roomId, owner, 2);   // 방장 포함 3명
        long withThreeMembers = countQueries(() -> payRoomService.getDetailForAdmin(roomId));

        addMembers(roomId, owner, 7);   // 방장 포함 10명
        long withTenMembers = countQueries(() -> payRoomService.getDetailForAdmin(roomId));

        System.out.printf("[쿼리 수] 관리자 방 상세 - 멤버 3명: %d, 멤버 10명: %d%n", withThreeMembers, withTenMembers);
        assertThat(withTenMembers).isEqualTo(withThreeMembers);
    }

    private long countQueries(Runnable action) {
        em.flush();
        em.clear();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    // 다른 사람이 방장인 방을 만들고 나를 멤버로 초대한다 (방장 이름을 꺼낼 때 지연 로딩이 생기는 상황)
    private void joinRoomsOwnedByOthers(int count) {
        for (int i = 0; i < count; i++) {
            User owner = saveUser("owner");
            Long roomId = payRoomService.create(owner.getId(), room("방" + seq)).getId();
            payRoomService.addMember(roomId, owner.getId(), me.getLoginId());
        }
    }

    private void addMembers(Long roomId, User owner, int count) {
        for (int i = 0; i < count; i++) {
            User member = saveUser("member");
            payRoomService.addMember(roomId, owner.getId(), member.getLoginId());
        }
    }

    private User saveUser(String prefix) {
        seq++;
        String id = prefix + seq;
        return userRepository.save(User.builder()
                .loginId(id)
                .name(id)
                .email(id + "@test.com")
                .build());
    }

    private PayRoomCreateRequest room(String title) {
        return PayRoomCreateRequest.builder()
                .title(title)
                .roundUnit(10)
                .build();
    }
}
