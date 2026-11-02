package CS.back.global.qa;

import CS.back.domain.booth.repository.BoothRepository;
import CS.back.domain.booth.service.BoothCooldownViewSyncService;
import CS.back.domain.event.dto.EventCreateRequestDto;
import CS.back.domain.event.entity.Event;
import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.repository.EventBoothSlotAssignmentRepository;
import CS.back.domain.event.repository.EventRepository;
import CS.back.domain.event.repository.EventRoleRepository;
import CS.back.domain.event.service.EventCascadeDeleteService;
import CS.back.domain.event.service.EventCooldownViewSyncService;
import CS.back.domain.event.service.EventServiceImpl;
import CS.back.domain.event.service.EventService;
import CS.back.domain.map.repository.MapLayoutRepository;
import CS.back.domain.map.util.ReactFlowMapLayoutPatcher;
import CS.back.domain.member.entity.Gender;
import CS.back.domain.member.entity.Member;
import CS.back.domain.member.repository.MemberRepository;
import CS.back.global.S3.S3UploadUtil;
import CS.back.global.S3.service.S3AsyncService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import javax.sql.DataSource;

/**
 * E.8-AZ-R 전용 executable test. 운영 main이나 기존 qa-mutation 컨테이너를 사용하지 않는다.
 * MySQL URL/manifest는 runner container에서만 전달되며, Event/EventRole/JPA/JDBC ownership은
 * 실제 구현을 사용한다. 외부 호출이 필요한 의존성만 Mockito mock으로 격리한다.
 */
public final class MutationSpringAtomicityRunner {
    private MutationSpringAtomicityRunner() { }

    public static void main(String[] args) throws Exception {
        String url = required("ATOMICITY_JDBC_URL");
        String user = required("ATOMICITY_DB_USER");
        String password = required("ATOMICITY_DB_PASSWORD");
        String manifest = required("ATOMICITY_RUN_MANIFEST");
        MutationAtomicityRunControl.Mode mode = MutationAtomicityRunControl.Mode.from(System.getenv("ATOMICITY_RUN_MODE"));
        if (mode == MutationAtomicityRunControl.Mode.CRASH) { runCrashMode(url, user, password, Path.of(manifest)); return; }
        if (mode == MutationAtomicityRunControl.Mode.RECOVER) { runRecoverMode(url, user, password, Path.of(manifest)); return; }
        IntegratedConfiguration.url = url; IntegratedConfiguration.user = user; IntegratedConfiguration.password = password;
        IntegratedConfiguration.manifest = manifest;
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(IntegratedConfiguration.class);
        context.refresh();
        JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
        JpaTransactionManager tm = context.getBean(JpaTransactionManager.class);
        EventService service = context.getBean(EventService.class);
        if (!org.springframework.aop.support.AopUtils.isAopProxy(service)) throw new IllegalStateException("EventServiceImpl is not a Spring transaction proxy");
        FaultInjectionControl faults = context.getBean(FaultInjectionControl.class);
        FaultInjectingOwnershipRepository faultRepository = context.getBean(FaultInjectingOwnershipRepository.class);
        JdbcMutationEventOwnershipRepository jdbcRepository = context.getBean(JdbcMutationEventOwnershipRepository.class);
        if (faultRepository.delegate() != jdbcRepository) throw new IllegalStateException("fault repository is not delegated to the actual JDBC repository");
        // Spring Boot 3.x의 Hibernate 기본값과 동일하게 맞춘다. 이 값을 빠뜨리면
        // programmatic EMF는 Board/EventRole 같은 Java 이름을 그대로 찾는다.
        try {
            MemberRepository members = context.getBean(MemberRepository.class);
            TransactionTemplate tx = new TransactionTemplate(tm);
            Long existingOrganizer = jdbc.query("select id from member where email=?", result -> result.next() ? result.getLong(1) : null,
                    "atomicity-owner@example.invalid");
            long organizerId = existingOrganizer != null ? existingOrganizer : tx.execute(status -> members.save(Member.createMember(
                    "atomicity-owner@example.invalid", "not-a-secret", "Atomicity Owner", "QA", Gender.OTHER,
                    "2000-01-01", null)).getId());
            if (organizerId != 1L) throw new IllegalStateException("isolated schema must assign synthetic organizer id 1");

            MockEnvironment environment = new MockEnvironment();
            environment.setActiveProfiles("qa-mutation");
            String eventJson = new ObjectMapper().findAndRegisterModules().writeValueAsString(new EventCreateRequestDto(
                    "Atomicity event", "synthetic image-less event", LocalDateTime.of(2031, 1, 1, 10, 0),
                    LocalDateTime.of(2031, 1, 1, 11, 0), "isolated MySQL", List.of(), List.of(), false));
            if (mode == MutationAtomicityRunControl.Mode.SEED) {
                String runId = optional("ATOMICITY_SEED_RUN_ID", "run-crash-001");
                String operationId = optional("ATOMICITY_SEED_OPERATION_ID", "op-crash-001");
                long seedEvent = createFixture(service, tx, faults, manifest, jdbc, organizerId, eventJson, runId, operationId);
                String eventKey = jdbc.queryForObject("select cast(resource_key_json as char) from mutation_run_ownership where run_id=? and operation_id=? and resource_type='EVENT'", String.class, runId, operationId);
                String eventHash = jdbc.queryForObject("select resource_key_sha256 from mutation_run_ownership where run_id=? and operation_id=? and resource_type='EVENT'", String.class, runId, operationId);
                String roleKey = jdbc.queryForObject("select cast(resource_key_json as char) from mutation_run_ownership where run_id=? and operation_id=? and resource_type='EVENT_ROLE'", String.class, runId, operationId);
                String roleHash = jdbc.queryForObject("select resource_key_sha256 from mutation_run_ownership where run_id=? and operation_id=? and resource_type='EVENT_ROLE'", String.class, runId, operationId);
                MutationAtomicityRunControl.writeNew(Path.of(required("ATOMICITY_SEED_MANIFEST")), MutationAtomicityRunControl.create(runId,operationId,seedEvent,organizerId,eventKey,eventHash,roleKey,roleHash,"atomicity-mysql/booster_qa_mutation"));
                Integer ownership = jdbc.queryForObject("select count(*) from mutation_run_ownership where run_id=? and operation_id=?", Integer.class, runId, operationId);
                if (ownership == null || ownership != 2) throw new IllegalStateException("seed ownership was not committed");
                context.getBean(FailFastS3AsyncService.class).assertNoCalls();
                System.out.println("IMAGELESS_S3_CALLS=0");
                return;
            }

            faults.configure("run-normal-001", "op-normal-001", 0, null);
            writeManifest(Path.of(manifest), "run-normal-001", "op-normal-001");
            tx.executeWithoutResult(status -> invoke(service, organizerId, eventJson));
            context.getBean(FailFastS3AsyncService.class).assertNoCalls();
            assertCountsOutsideTransaction(url, user, password, 1, 1, 2, "normal-commit");
            assertFaultStats(faults, 2, 2, "normal-commit");
            long eventId = jdbc.queryForObject("select id from event", Long.class);
            MutationMysqlLiveRollbackAdapter adapter = new MutationMysqlLiveRollbackAdapter(url, user, password, Path.of(required("ATOMICITY_ROLLBACK_JOURNAL")));
            MutationMysqlLiveRollbackAdapter.Outcome rollback = adapter.rollback("run-normal-001", "op-normal-001", MutationMysqlLiveRollbackAdapter.FailurePoint.NONE);
            if (!"applied".equals(rollback.status()) || rollback.eventId() != eventId) throw new IllegalStateException("normal live rollback did not apply");
            context.getBean(FailFastS3AsyncService.class).assertNoCalls();
            assertCountsOutsideTransaction(url, user, password, 0, 0, 2, "normal-live-rollback");
            Integer rolledBack = jdbc.queryForObject("select count(*) from mutation_run_ownership where ownership_status='ROLLED_BACK'", Integer.class);
            if (rolledBack == null || rolledBack != 2) throw new IllegalStateException("ownership audit was not preserved as ROLLED_BACK");
            MutationMysqlLiveRollbackAdapter.Outcome retry = adapter.rollback("run-normal-001", "op-normal-001", MutationMysqlLiveRollbackAdapter.FailurePoint.NONE);
            if (!"already-rolled-back".equals(retry.status())) throw new IllegalStateException("rollback retry was not idempotent");
            long missingEvent = createFixture(service, tx, faults, manifest, jdbc, organizerId, eventJson, "run-missing-001", "op-missing-001");
            jdbc.update("delete from mutation_run_ownership where run_id=? and operation_id=? and resource_type='EVENT_ROLE'", "run-missing-001", "op-missing-001");
            expectRefusal(() -> adapter.rollback("run-missing-001", "op-missing-001", MutationMysqlLiveRollbackAdapter.FailurePoint.NONE), "ownership-missing"); assertFixturePreserved(url,user,password,missingEvent,1,1,"run-missing-001","op-missing-001","ownership-missing");
            long hashEvent = createFixture(service, tx, faults, manifest, jdbc, organizerId, eventJson, "run-hash-001", "op-hash-001");
            jdbc.update("update mutation_run_ownership set resource_key_sha256=? where run_id=? and operation_id=? and resource_type='EVENT'", "0".repeat(64), "run-hash-001", "op-hash-001");
            expectRefusal(() -> adapter.rollback("run-hash-001", "op-hash-001", MutationMysqlLiveRollbackAdapter.FailurePoint.NONE), "hash-mismatch"); assertFixturePreserved(url,user,password,hashEvent,1,2,"run-hash-001","op-hash-001","hash-mismatch");
            long foreignEvent = createFixture(service, tx, faults, manifest, jdbc, organizerId, eventJson, "run-a-001", "op-a-001");
            expectRefusal(() -> adapter.rollback("run-b-001", "op-b-001", MutationMysqlLiveRollbackAdapter.FailurePoint.NONE), "foreign-run"); assertFixturePreserved(url,user,password,foreignEvent,1,2,"run-a-001","op-a-001","foreign-run");
            long childEvent = createFixture(service, tx, faults, manifest, jdbc, organizerId, eventJson, "run-child-001", "op-child-001");
            long extraMember = tx.execute(status -> members.save(Member.createMember("atomicity-child@example.invalid","not-a-secret","Atomicity Child","QA",Gender.OTHER,"2000-01-02",null)).getId());
            jdbc.update("insert into event_role (created_at, updated_at, role, event_id, member_id) values (now(6),now(6),'STAFF',?,?)", childEvent, extraMember);
            expectRefusal(() -> adapter.rollback("run-child-001", "op-child-001", MutationMysqlLiveRollbackAdapter.FailurePoint.NONE), "unexpected-child"); assertFixturePreserved(url,user,password,childEvent,2,2,"run-child-001","op-child-001","unexpected-child");
            long failureEvent = createFixture(service, tx, faults, manifest, jdbc, organizerId, eventJson, "run-failure-001", "op-failure-001");
            expectRefusal(() -> adapter.rollback("run-failure-001", "op-failure-001", MutationMysqlLiveRollbackAdapter.FailurePoint.AFTER_ROLE_DELETE), "after-role-delete"); assertFixturePreserved(url,user,password,failureEvent,1,2,"run-failure-001","op-failure-001","after-role-delete");
            System.out.println("E8AZR81_RESULT=PASS guards=missing,hash,foreign,child transaction-failure=after-role-delete s3-put=0");
        } finally {
            context.close();
        }
    }

    private static void runCrashMode(String url, String user, String password, Path manifestPath) {
        MutationAtomicityRunControl.requireCrashEnvironment(System.getenv());
        MutationAtomicityRunControl.Manifest manifest = MutationAtomicityRunControl.read(manifestPath);
        if (!url.contains("//atomicity-mysql:3306/booster_qa_mutation") || !manifest.jdbcTarget().equals("atomicity-mysql/booster_qa_mutation")) throw new IllegalStateException("CRASH manifest target mismatch");
        MutationMysqlLiveRollbackAdapter adapter = new MutationMysqlLiveRollbackAdapter(url, user, password, Path.of(required("ATOMICITY_ROLLBACK_JOURNAL")), MutationRollbackCrashCheckpoint.fromEnvironment());
        adapter.rollback(manifest.runId(), manifest.operationId(), MutationMysqlLiveRollbackAdapter.FailurePoint.NONE);
    }

    private static void runRecoverMode(String url, String user, String password, Path manifestPath) {
        MutationAtomicityRunControl.Manifest manifest = MutationAtomicityRunControl.read(manifestPath);
        Path journal = Path.of(required("ATOMICITY_ROLLBACK_JOURNAL"));
        if (!url.contains("//atomicity-mysql:3306/booster_qa_mutation") || !manifest.jdbcTarget().equals("atomicity-mysql/booster_qa_mutation") || !Files.isRegularFile(journal)) throw new IllegalStateException("RECOVER target or journal invalid");
        String journalText;
        try { journalText = Files.readString(journal); } catch (java.io.IOException failure) { throw new IllegalStateException("RECOVER journal unreadable", failure); }
        boolean prepared = journalText.contains("\"phase\":\"PREPARED\"") && journalText.contains("\"runId\":\"" + manifest.runId() + "\"") && journalText.contains("\"operationId\":\"" + manifest.operationId() + "\"");
        boolean terminal = journalText.contains("\"phase\":\"COMMITTED\"") || journalText.contains("\"phase\":\"ALREADY_ROLLED_BACK\"");
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            MutationRecoveryJdbcSnapshot.Value snapshot = MutationRecoveryJdbcSnapshot.load(connection, manifest, prepared, terminal);
            MutationAtomicityRunControl.RecoveryDecision decision = snapshot.state() == null ? MutationAtomicityRunControl.RecoveryDecision.RECOVERY_REJECTED : MutationAtomicityRunControl.classify(snapshot.state());
            if (decision == MutationAtomicityRunControl.RecoveryDecision.ROLLBACK_REQUIRED) { new MutationMysqlLiveRollbackAdapter(url,user,password,journal).rollback(manifest.runId(),manifest.operationId(),MutationMysqlLiveRollbackAdapter.FailurePoint.NONE); return; }
            if (decision == MutationAtomicityRunControl.RecoveryDecision.JOURNAL_FINALIZATION_REQUIRED) { MutationAtomicityRunControl.appendFinalization(journal,manifest,"ALREADY_ROLLED_BACK"); return; }
            if (decision == MutationAtomicityRunControl.RecoveryDecision.ALREADY_FINALIZED) return;
            throw new IllegalStateException("RECOVER rejected due to snapshot/journal mismatch");
        } catch (java.sql.SQLException failure) { throw new IllegalStateException("RECOVER JDBC target unavailable", failure); }
    }

    @Configuration
    @EnableJpaAuditing
    @EnableJpaRepositories(basePackages = "CS.back.domain")
    @EnableTransactionManagement
    static class IntegratedConfiguration {
        static String url, user, password, manifest;
        @Bean DataSource dataSource() { return new DriverManagerDataSource(url, user, password); }
        @Bean(name = "entityManagerFactory") LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
            LocalContainerEntityManagerFactoryBean emf = new LocalContainerEntityManagerFactoryBean(); emf.setDataSource(dataSource); emf.setPackagesToScan("CS.back.domain");
            HibernateJpaVendorAdapter a = new HibernateJpaVendorAdapter(); a.setDatabasePlatform("org.hibernate.dialect.MySQLDialect"); emf.setJpaVendorAdapter(a);
            emf.setJpaPropertyMap(java.util.Map.of("hibernate.hbm2ddl.auto","validate","hibernate.physical_naming_strategy","org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy","hibernate.implicit_naming_strategy","org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy")); return emf;
        }
        @Bean JpaTransactionManager transactionManager(jakarta.persistence.EntityManagerFactory emf) { return new JpaTransactionManager(emf); }
        @Bean JdbcTemplate jdbcTemplate(DataSource ds) { return new JdbcTemplate(ds); }
        @Bean JdbcMutationEventOwnershipRepository jdbcMutationEventOwnershipRepository(JdbcTemplate jdbc) { return new JdbcMutationEventOwnershipRepository(jdbc); }
        @Bean FaultInjectionControl faultInjectionControl() { return new FaultInjectionControl(); }
        @Bean @Primary FaultInjectingOwnershipRepository mutationEventOwnershipRepository(JdbcMutationEventOwnershipRepository jdbc, FaultInjectionControl faults) { return new FaultInjectingOwnershipRepository(jdbc, faults); }
        @Bean MutationEventOwnershipService mutationEventOwnershipService(MutationEventOwnershipRepository r) { MockEnvironment e=new MockEnvironment(); e.setActiveProfiles("qa-mutation"); return new MutationEventOwnershipService(e,r,manifest,"test-manifest-key"); }
        @Bean FailFastS3AsyncService s3AsyncService() { return new FailFastS3AsyncService(); }
        @Bean EventServiceImpl eventServiceImpl(EventRepository events, EventRoleRepository roles, MemberRepository members, MutationEventOwnershipService ownership, S3AsyncService s3) {
            return new EventServiceImpl(events,roles,stub(EventCascadeDeleteService.class),members,stub(BoothRepository.class),stub(EventBoothSlotAssignmentRepository.class),stub(MapLayoutRepository.class),stub(ReactFlowMapLayoutPatcher.class),new S3UploadUtil(s3),new ObjectMapper().findAndRegisterModules(),s3,stub(BoothCooldownViewSyncService.class),stub(EventCooldownViewSyncService.class),ownership);
        }
    }

    /** JRE에서도 동작하는 Mockito subclass maker만 쓴다. inline agent attach는 금지한다. */
    private static <T> T stub(Class<T> type) {
        return org.mockito.Mockito.mock(type, org.mockito.Mockito.withSettings().mockMaker(org.mockito.MockMakers.SUBCLASS));
    }

    /**
     * 이미지 없는 경로가 storage client에 닿는 즉시 test-only runner를 실패시킨다.
     * Mockito verification은 JRE 환경에서 agent attach를 요구할 수 있어 사용하지 않는다.
     */
    static final class FailFastS3AsyncService extends S3AsyncService {
        private int calls;
        FailFastS3AsyncService() { super(null, new CS.back.global.S3.S3StoragePolicy(false, "", ""), "test", (CS.back.global.qa.MutationS3WriteAheadLedger) null); }
        private RuntimeException unexpected(String operation) { calls++; return new IllegalStateException("unexpected S3 operation: " + operation); }
        void assertNoCalls() { if (calls != 0) throw new IllegalStateException("unexpected S3 operation count: " + calls); }
        @Override public java.util.concurrent.CompletableFuture<String> uploadFile(String key, byte[] data, String contentType) { throw unexpected("upload"); }
        @Override public java.util.concurrent.CompletableFuture<Void> deleteFile(String key) { throw unexpected("delete"); }
        @Override public java.util.concurrent.CompletableFuture<Void> deleteFiles(List<String> keys) { throw unexpected("delete-many"); }
        @Override public java.util.concurrent.CompletableFuture<List<String>> listFilesInFolderAsync(String path) { throw unexpected("list"); }
        @Override public List<String> listFilesInFolder(String path) { throw unexpected("list-sync"); }
        @Override public java.util.concurrent.CompletableFuture<String> updateFile(String oldUrl, String key, byte[] data, String contentType) { throw unexpected("update"); }
        @Override public List<String> extractManagedUrls(String raw) { throw unexpected("extract"); }
    }

    private static EventServiceImpl transactional(EventServiceImpl target, JpaTransactionManager tm) {
        TransactionInterceptor advice = new TransactionInterceptor(tm, new AnnotationTransactionAttributeSource());
        ProxyFactory proxy = new ProxyFactory(target);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(advice);
        return (EventServiceImpl) proxy.getProxy();
    }

    private static EventServiceImpl service(EventRepository events, EventRoleRepository roles, MemberRepository members,
            MutationEventOwnershipService ownership) {
        S3AsyncService s3 = org.mockito.Mockito.mock(S3AsyncService.class);
        return new EventServiceImpl(events, roles,
                org.mockito.Mockito.mock(EventCascadeDeleteService.class), members,
                org.mockito.Mockito.mock(BoothRepository.class), org.mockito.Mockito.mock(EventBoothSlotAssignmentRepository.class),
                org.mockito.Mockito.mock(MapLayoutRepository.class), org.mockito.Mockito.mock(ReactFlowMapLayoutPatcher.class),
                new S3UploadUtil(s3), new ObjectMapper(), s3,
                org.mockito.Mockito.mock(BoothCooldownViewSyncService.class),
                org.mockito.Mockito.mock(EventCooldownViewSyncService.class), ownership);
    }

    private static long createFixture(EventService service, TransactionTemplate tx, FaultInjectionControl faults, String manifest, JdbcTemplate jdbc, long organizerId, String json, String runId, String operationId) { faults.configure(runId, operationId, 0, null); writeManifest(Path.of(manifest), runId, operationId); tx.executeWithoutResult(status -> invoke(service, organizerId, json)); Long id=jdbc.queryForObject("select event_id from mutation_run_ownership where run_id=? and operation_id=? and resource_type='EVENT'",Long.class,runId,operationId); if(id==null) throw new IllegalStateException("fixture event ownership missing"); return id; }
    private static void expectRefusal(Runnable action,String label) { try { action.run(); throw new IllegalStateException(label+" was not refused"); } catch(IllegalStateException expected) { if((label+" was not refused").equals(expected.getMessage())) throw expected; } }
    private static void assertFixturePreserved(String url,String user,String password,long eventId,int roles,int ownership,String run,String operation,String label) { try(Connection c=DriverManager.getConnection(url,user,password); PreparedStatement s=c.prepareStatement("select (select count(*) from event where id=?),(select count(*) from event_role where event_id=?),(select count(*) from mutation_run_ownership where run_id=? and operation_id=?),(select count(*) from mutation_run_ownership where run_id=? and operation_id=? and ownership_status='CREATED')")){s.setLong(1,eventId);s.setLong(2,eventId);s.setString(3,run);s.setString(4,operation);s.setString(5,run);s.setString(6,operation);try(ResultSet r=s.executeQuery()){r.next();if(r.getInt(1)!=1||r.getInt(2)!=roles||r.getInt(3)!=ownership||r.getInt(4)!=ownership)throw new IllegalStateException("fixture changed: "+label);}}catch(SQLException e){throw new IllegalStateException("fixture verification: "+label,e);} }
    private static void invoke(EventService service, long organizerId, String json) {
        try { service.createEvent(organizerId, json, List.of()).join(); }
        catch (RuntimeException exception) { throw exception; }
        catch (Exception exception) { throw new IllegalStateException(exception); }
    }
    private static MySqlDuplicateViolation expectMySqlUniqueRollback(TransactionTemplate tx, Runnable body, String url, String user, String password, String label, String expectedConstraint) {
        try {
            tx.executeWithoutResult(status -> body.run());
            throw new IllegalStateException(label + " did not fail");
        } catch (RuntimeException expected) {
            SQLException sql = findSqlException(expected);
            if (sql == null) throw new IllegalStateException(label + " did not expose SQLException", expected);
            if (sql.getErrorCode() != 1062 || !"23000".equals(sql.getSQLState())) throw new IllegalStateException(label + " unexpected MySQL duplicate details: code=" + sql.getErrorCode() + " state=" + sql.getSQLState(), expected);
            String message = sql.getMessage();
            if (message == null || !message.contains(expectedConstraint)) throw new IllegalStateException(label + " expected constraint " + expectedConstraint + " but MySQL message differed", expected);
            assertCountsOutsideTransaction(url, user, password, 1, 1, 2, label);
            return new MySqlDuplicateViolation(sql.getErrorCode(), sql.getSQLState(), expectedConstraint);
        }
    }
    private static SQLException findSqlException(Throwable exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            if (current instanceof SQLException sql) {
                for (SQLException candidate = sql; candidate != null; candidate = candidate.getNextException()) {
                    if (candidate.getErrorCode() == 1062 && "23000".equals(candidate.getSQLState())) return candidate;
                }
                return sql;
            }
        }
        return null;
    }
    private static void assertCountsOutsideTransaction(String url, String user, String password, int event, int role, int ownership, String phase) {
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement("select (select count(*) from event), (select count(*) from event_role), (select count(*) from mutation_run_ownership)");
             ResultSet result = statement.executeQuery()) {
            if (!result.next()) throw new IllegalStateException("missing count row " + phase);
            int e = result.getInt(1); int r = result.getInt(2); int o = result.getInt(3);
            if (e != event || r != role || o != ownership) throw new IllegalStateException("rollback/count mismatch " + phase + ": " + e + "/" + r + "/" + o);
        } catch (java.sql.SQLException exception) { throw new IllegalStateException("out-of-band count query failed " + phase, exception); }
    }
    private static void assertFaultStats(FaultInjectionControl faults, int attempts, int successes, String label) {
        if (faults.attempts() != attempts || faults.delegateSuccesses() != successes) throw new IllegalStateException("fault wiring mismatch " + label + ": " + faults.attempts() + "/" + faults.delegateSuccesses());
    }
    private static String required(String name) { String value = System.getenv(name); if (value == null || value.isBlank()) throw new IllegalStateException("missing " + name); return value; }
    private static String optional(String name, String fallback) { String value = System.getenv(name); return value == null || value.isBlank() ? fallback : value; }
    private static void writeManifest(Path path, String runId, String operationId) {
        try { Files.writeString(path, "{\"approved\":true,\"runId\":\"" + runId + "\",\"operationId\":\"" + operationId + "\",\"engineId\":\"358756e5-d0b6-4e79-9c90-599b3a10f223\",\"composeProject\":\"booster-qa-mutation\",\"mysqlDatabase\":\"booster_qa_mutation\",\"organizerMemberId\":1,\"allowedOperation\":\"IMAGELESS_EVENT_CREATE\",\"imagesAllowed\":false,\"judgingEnabled\":false}"); }
        catch (Exception exception) { throw new IllegalStateException("cannot update test-only manifest", exception); }
    }

    static final class FaultInjectionControl {
        private String runId, operationId, forcedResourceHash;
        private int failAtAttempt, attempts, delegateSuccesses;
        synchronized void configure(String runId, String operationId, int failAtAttempt, String forcedResourceHash) {
            this.runId = runId; this.operationId = operationId; this.failAtAttempt = failAtAttempt; this.forcedResourceHash = forcedResourceHash;
            this.attempts = 0; this.delegateSuccesses = 0;
        }
        synchronized MutationEventOwnershipRepository.MutationEventOwnershipRow beforeInsert(MutationEventOwnershipRepository.MutationEventOwnershipRow row) {
            if (!matches(row)) return row;
            attempts++;
            if (failAtAttempt == attempts) throw new IllegalStateException("injected ownership insert failure at attempt " + attempts);
            if (forcedResourceHash != null && "EVENT".equals(row.resourceType())) return new MutationEventOwnershipRepository.MutationEventOwnershipRow(row.runId(), row.operationId(), row.operationSequence(), row.resourceType(), row.eventId(), row.roleMemberId(), row.ownerMemberId(), row.ownershipStatus(), row.expectedStateHash(), row.resourceKeyJson(), forcedResourceHash, row.recordedAt());
            return row;
        }
        synchronized void delegateSucceeded(MutationEventOwnershipRepository.MutationEventOwnershipRow row) { if (matches(row)) delegateSuccesses++; }
        synchronized int attempts() { return attempts; }
        synchronized int delegateSuccesses() { return delegateSuccesses; }
        private boolean matches(MutationEventOwnershipRepository.MutationEventOwnershipRow row) { return runId != null && runId.equals(row.runId()) && operationId.equals(row.operationId()); }
    }

    static final class FaultInjectingOwnershipRepository implements MutationEventOwnershipRepository {
        private final JdbcMutationEventOwnershipRepository delegate;
        private final FaultInjectionControl faults;
        FaultInjectingOwnershipRepository(JdbcMutationEventOwnershipRepository delegate, FaultInjectionControl faults) { this.delegate = delegate; this.faults = faults; }
        @Override public void claim(MutationEventRunContext context) { delegate.claim(context); }
        @Override public void insert(MutationEventOwnershipRow row) {
            MutationEventOwnershipRow effective = faults.beforeInsert(row);
            delegate.insert(effective);
            faults.delegateSucceeded(row);
        }
        JdbcMutationEventOwnershipRepository delegate() { return delegate; }
    }

    private record MySqlDuplicateViolation(int errorCode, String sqlState, String constraintName) { }
}
