# infra

## 로컬 실행

```bash
cd infra
cp .env.example .env      # 비밀번호를 바꾼다
docker compose up -d --wait
```

| 서비스 | 이미지 | 접속 |
| --- | --- | --- |
| oracle | `gvenzl/oracle-free:23.26.4` | `localhost:1521/FREEPDB1`, 계정은 `.env`의 `APP_USER` |
| rabbitmq | `rabbitmq:4.4.1-management` | MQTT `localhost:1883`, AMQP `localhost:5672`, 관리 화면 `http://localhost:15672` |

모든 포트는 호스트의 127.0.0.1에만 엽니다. RabbitMQ는 계정 없이 붙는 MQTT 접속을 받지 않습니다. Oracle 데이터는 `oradata` 볼륨에 남습니다.

## 구성

- Docker Compose (Oracle Free, RabbitMQ, core, agent, simulator, Nginx, certbot)
- Terraform (VPC, 보안그룹, EC2, EIP, Route53, 백업용 S3)
- Nginx 설정 (HTTPS, 정적 파일, SSE 경로)
