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
| mosquitto | `eclipse-mosquitto:2.1.4-alpine` | `localhost:1883` |

두 포트 모두 호스트의 127.0.0.1에만 엽니다. Oracle 데이터는 `oradata` 볼륨에 남습니다.

## 구성

- Docker Compose (Oracle Free, Mosquitto, core, agent, simulator, Nginx, certbot)
- Terraform (VPC, 보안그룹, EC2, EIP, Route53, 백업용 S3)
- Nginx 설정 (HTTPS, 정적 파일, SSE 경로)
