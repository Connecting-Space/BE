package CS.back.domain.member.entity;

import CS.back.domain.event.entity.EventRole;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Entity
@Getter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, unique = true, length = 50)
    private String email;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "address", nullable = false)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false)
    private Gender gender;

    @Column(name = "birthday", nullable = false)
    private String birthday;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role;

    // EventRole 연관관계
    @Builder.Default
    @OneToMany(mappedBy = "member", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    private List<EventRole> eventRoles = new ArrayList<>();

    public static Member createMember(String email, String password, String name, String address, Gender gender, String birthday) {
        return Member.builder()
                .email(email)
                .password(password)
                .name(name)
                .address(address)
                .gender(gender)
                .birthday(birthday)
                .role(Role.USER)
                .build();
    }

    /*
     * 관리자 생성 메서드 (역할: ADMIN)
     */
    public static Member createAdmin(String email, String password, String name, String address, Gender gender, String birthday) {
        return Member.builder()
                .email(email)
                .password(password)
                .name(name)
                .address(address)
                .gender(gender)
                .birthday(birthday)
                .role(Role.ADMIN)
                .build();
    }

    /*
     * 사용자 역할 업데이트
     */
    public void updateRole(Role newRole) {
        this.role = newRole;
    }

    /*
     * 사용자 정보 업데이트
     */
    public void updateMemberInfo(String password, String name, String address, Gender gender, String birthday) {
        this.password = password;
        this.name = name;
        this.address = address;
        this.gender = gender;
        this.birthday = birthday;
    }

    /*
     * 비밀번호 업데이트
     */
    public void updatePassword(String password) {
        this.password = password;
    }

    // EventRole 헬퍼
    public void addEventRole(EventRole eventRole) {
        eventRoles.add(eventRole);
        eventRole.setMember(this);
    }

    public void removeEventRole(EventRole eventRole) {
        eventRoles.remove(eventRole);
        eventRole.setMember(null);
    }
}
