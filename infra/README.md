# infra

## 로컬 실행

```bash
cd infra
cp .env.example .env      # 비밀번호를 바꾼다
docker compose up -d --build --wait
```

| 서비스 | 이미지 | 접속 |
| --- | --- | --- |
| oracle | `gvenzl/oracle-free:23.26.4` | `localhost:1521/FREEPDB1`, 계정은 `.env`의 `APP_USER` |
| rabbitmq | `rabbitmq:4.4.1-management` | MQTT `localhost:1883`, AMQP `localhost:5672`, 관리 화면 `http://localhost:15672` |
| core | `../core/Dockerfile`로 만듦 | API `http://localhost:8080`, 상태 `/actuator/health` |
| simulator | `../simulator/Dockerfile`로 만듦 | 포트 없음. 찍은 파일은 `simulator-out` 볼륨 |

모든 포트는 호스트의 127.0.0.1에만 엽니다. RabbitMQ는 계정 없이 붙는 MQTT 접속을 받지 않습니다. Oracle 데이터는 `oradata` 볼륨에 남습니다.

core는 Oracle과 RabbitMQ가 준비된 뒤에 뜨고, 처음 뜰 때 Flyway로 스키마를 만든 뒤 게임 시계를 돌립니다. 시뮬레이터는 core가 건 시계를 받을 때까지 기다렸다가 따라 찍습니다. 두 컨테이너의 시간대는 `Asia/Seoul`입니다.

```bash
docker compose logs -f core simulator              # 둘이 함께 도는지
docker compose exec simulator sh -c 'wc -l /app/out/*/messages.jsonl'
```

시뮬레이터는 다시 뜨면 시계의 기준 게임 시각부터 지금까지를 처음부터 다시 찍고, 실행마다 `simulator-out`에 새 폴더를 만듭니다. 이어 갈 상태를 저장하는 것은 아직 없어서(2단계 3번), 오래 돈 뒤에 다시 뜨면 따라잡는 데 시간이 걸리고 볼륨이 커집니다. 지우는 장치도 아직 없습니다.

게임 시계의 기준은 DB에 남으므로 컨테이너를 다시 띄워도 같은 시계를 씁니다. 내려 둔 동안의 실제 시간도 배속만큼 게임 시간으로 흘러간 것으로 셉니다. 시계를 처음부터 다시 시작하려면 볼륨까지 지워야 합니다(`docker compose down -v`). 데이터가 모두 사라집니다.

## 구성

- Docker Compose (Oracle Free, RabbitMQ, core, agent, simulator, Nginx, certbot)
- Terraform (VPC, 보안그룹, EC2, EIP, Route53, 백업용 S3)
- Nginx 설정 (HTTPS, 정적 파일, SSE 경로)
