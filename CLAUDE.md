# quada_particles — 작업 안내

Minecraft 26.4.1 클라 전용 Fabric 모드 QuadaParticles(mod id `quadaparticles`) — 리소스팩의 JSON 을 진짜 파티클로 등록한다.

- 설계 정본: 하네스 `projects/custom_particle_mod/design/파티클_등록과_규격/plan.md`(짜임 3절 · JSON 규격 4절 · 만드는 순서 6절)
- ⚠ **독립 제작 울타리** — 무엇이든 열기 전에 하네스 `projects/custom_particle_mod/design/파티클_등록과_규격/rawplan.md` 1절을 읽는다
- 빌드: `JAVA_HOME="C:/Program Files/Java/jdk-25.0.4.1+1" ./gradlew build` → `build/libs/quadaparticles-<판>+26.4.1.jar` · 단위 시험(JUnit)이 같이 돈다
- 컴파일 전용 jar: `.libs/` 에 26.4.1 클라 프로필의 Iris · Figura 를 복사한다(이름은 `gradle.properties` `iris_jar` · `figura_jar` · git 에 안 올린다) · `luaj_jar` 는 Figura jar 안 `META-INF/jars/` 에서 꺼내 같은 폴더에 둔다
- 게임 없이 보기: 하네스 `particle_visual.py` 가 `build/libs` 의 최신 jar 로 `core/tool/SimDump` 를 부른다 — `core/` 를 고쳤으면 빌드부터
- 판: `gradle.properties` `mod_version` — jar 코드가 바뀌면 올린다
- 올리기: 하네스 `repos.py publish quadaparticles` 로만 · 배포: 하네스 `deploy_2641.py`
- README: 영어 겉장 · 자세한 것은 `docs/`(원본 하네스 `projects/mc_repositories/wiki/MCmod_QuadaParticles/` → `repos.py wiki quadaparticles`)

## 규칙

- **`core/` 는 마인크래프트 클래스를 쓰지 않는다** — 시뮬 도구가 게임 없이 이 폴더만 돌린다(`IsolationTest` 가 막는다)
- **바닐라를 건드리는 것은 `mc/mixin/` 뿐이다** — 접근자 여섯과, 미리 짤 파이프라인 목록에 우리 것을 더하는 하나. 더할 때마다 까닭을 그 파일에 적는다
- **묶음은 `ParticleGroup` 을 바로 물려받는다** — `QuadParticleGroup` 을 물려받으면 AsyncParticles 가 다른 스레드에서 돌린다
- **`createParticle` 은 어느 스레드에서 불려도 되게 짠다** — 블록 animateTick 이 다른 스레드에서 돌 수 있다
- **새 파이프라인은 `QuadaLayers` 의 `layer()` · `soft()` 로만 만든다** — `layer()` 것은 `addon/iris` 가 켜질 때 한 번 맡긴다(안 맡긴 것은 셰이더팩 화면에서 그리기를 통째로 건너뛴다). 둘 다 팩을 읽을 때 미리 짠다(빠지면 처음 쓰는 순간 화면이 멈칫한다)
- **층마다 투명 단계 셋도 같이 낸다** — 빠지면 «향상된 투명도» 를 켠 화면에서 예외가 난다
- **Iris 클래스는 `addon/iris`, Figura 클래스는 `addon/figura` 밖에서 쓰지 않는다** — 둘 다 없이도 켜져야 한다(`IsolationTest` 가 막는다)
- **모양 셈은 `core/shape` 의 `Shaper` 한 벌이다** — 게임도 시뮬 도구도 이것으로 그린다. 꼭짓점을 다른 곳에서 만들지 않는다
- **`SoftRenderer` 는 등록할 때 하나씩 새로 만들게 한다** — 게임이 월드 · 손 · 화면마다 따로 비운다. 하나를 나눠 쓰면 게임이 꺼진다
- **셰이더팩 화면의 벽 너머는 깊이 시험을 끄지 않고 눈앞으로 당겨 그린다** — 끄면 1인칭 팔까지 덮는다
- **셈은 `SimParticle` 한 벌이다** — 차례(중력 → 이동 → 마찰)와 수명은 바닐라와 같게 둔다. 다르면 같은 숫자가 다르게 난다
- **바닐라 칸(자리 · 속도 · 중력 · 색)은 부른 쪽 것이다** — Figura 가 바로 읽고 쓴다. 틱마다 가져와 셈하고 도로 넣는다
- **난수는 씨앗값에서만 뽑는다** — `Math.random` 을 섞으면 화면마다 모습이 갈린다 · 멀다고 수식을 건너뛰면 난수 차례가 어긋나 역시 갈린다
- **마인크래프트에 닿는 것은 `SimWorld`(묻기) · `Out`(내보내기) 두 창구로만** — `LevelWorld` 와 시뮬의 `BoxWorld` 가 같은 창구를 채운다
- **서버가 정하는 것(바람 · 힘 지점 · 켜 둔 뿌리개 · 지우기)의 이름은 CH 와의 약속이다** — 전역 상태 `quadaParticles`(`addon/figura/SharedState` 가 읽어 `mc/part/Shared` 로 넘긴다) · 하네스 `custom_particle.ms` 와 같이 고친다
- **`/ptc` 는 우리가 신호를 먼저 받아 튼다**(`addon/figura/PtcSignals`) — 아바타는 못 듣는다. 이 모드가 없는 화면에서는 템플릿 `customParticles.lua` 가 튼다 → 신호의 칸을 바꾸면 CH `custom_particle.ms` · 템플릿도 같이 고친다
- **흩는 셈은 `core/sim/Scatter` 한 벌이다** — 템플릿 `customParticles.lua` · 하네스 `particle_visual.py` 와 뽑는 차례까지 같다(`ScatterTest`). 다르면 화면마다 자리가 갈린다
- **한 번 트는 길은 `api/Burst` 하나다** — `/ptc` 도 다른 모드도 이것으로 부른다. 밖에서 쓰는 이름이라 바꾸지 않고 더하기만 한다
- **리플레이를 건너뛰면 지나온 신호가 한꺼번에 온다** — `addon/flashback/ReplayJump` 가 알아보고 버린다(Flashback 은 이름으로만 부른다 · 없어도 켜진다)
- **파티클 묶음은 `for` 로만 훑는다** — AsyncParticles 가 통을 바꿔 끼우고, 그 통의 `stream()` 은 빈 칸까지 내서 게임이 꺼진다
- **저절로 나오기는 클라 틱에서 따로 뽑는다(`mc/auto`)** — 바닐라 블록 뽑기에 얹으면 다른 스레드에서 돈다. 이름을 잇는 `Sources` 는 월드 · 태그 · 팩이 바뀌면 새로 만든다
- **화면에 드는지는 `Sight` 가 틱 끝에 적어 둔 상자로 묶어서 묻는다** — 틱 사이에 자리 · 크기 · 생사를 바꾸는 길을 더하면 `QuadaParticle.moved()` 를 부른다(안 부르면 화면 가장자리에서 사라지거나 죽은 것이 그려진다)
- **막을 것 없는 칸은 `OpenAir` 가 한 틱 기억하고, 그런 곳만 지나면 블록에 묻지 않는다** — 기준은 바닐라 `BlockCollisions` 와 같다 · 게임 판을 올리면 `CellsTest` 가 바닐라 코드와 견준다
- **서로 밀기(`Crowd`)는 틱 앞에 모두의 자리를 떠 놓고 셈한다** — 훑는 차례가 화면마다 달라도 같은 모습이 되게. 밀림은 자리에만 주고 속도로 남기지 않는다(남기면 몇 칸씩 날아간다)
- **팩의 JSON 은 `mc/reg/PackFiles` 로 읽는다** — 어느 팩의 어느 파일이 틀렸는지 알리는 꼴이 하나다
- **떠 있는 것을 한꺼번에 지우는 일은 `Sweep` 하나로 한다** — 갓 태어나 아직 묶음 밖에 있는 것까지 지우려고 두 틱을 쥐고 있는다
- **새 칸은 `SpecReader` 의 «아는 칸» 과 `docs/` 에 같이 넣는다** — 모르는 칸은 오류로 알린다
- **등록부를 연 뒤에는 `finally` 로 닫는다** · `freeze()` 를 다시 부르지 않는다(태그가 묶여 있어 예외)
- **리소스 읽기를 멈추지 않는다** — 틀린 파일은 로그에 적고 그 이름만 앞 판을 이어 쓴다
- **화면 글에 굵게를 쓰지 않는다**
