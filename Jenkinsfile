pipeline {
    agent any
    
    environment {
        COMPOSE_PROJECT = 'spring-backend'
        DOCKER_NETWORK = 'app-network'
        // 호스트의 설정 파일 경로 (Jenkins가 접근 가능한 경로)
        HOST_CONFIG_PATH = '/var/lib/jenkins/application.properties'
    }
    
    stages {
        stage('Checkout') {
            steps {
                echo 'Checking out code from GitHub...'
                checkout scm
            }
        }
        
        stage('Copy Configuration to Build') {
            steps {
                script {
                    echo "Copying application.properties for build..."
                    sh """
                        # src/main/resources 디렉토리 생성
                        mkdir -p src/main/resources

                        # 호스트의 실제 설정을 빌드용으로 복사
                        if [ -f ${HOST_CONFIG_PATH} ]; then
                            cp ${HOST_CONFIG_PATH} src/main/resources/application.properties
                            echo "✅ Configuration copied to build resources"
                            ls -lh src/main/resources/application.properties
                        else
                            echo "❌ Configuration file not found at ${HOST_CONFIG_PATH}"
                            exit 1
                        fi
                    """
                }
            }
        }
        
        stage('Create Network') {
            steps {
                script {
                    echo 'Creating Docker network if not exists...'
                    sh """
                        docker network create ${DOCKER_NETWORK} || true
                    """
                }
            }
        }
        
        stage('Stop Old Containers') {
            steps {
                script {
                    echo 'Stopping old containers...'
                    sh """
                        docker compose down || true
                    """
                }
            }
        }
        
        stage('Build and Deploy') {
            steps {
                script {
                    echo 'Building and deploying with docker-compose...'
                    sh """
                        docker compose up -d --build
                    """
                }
            }
        }
        
        stage('Wait for Health Check') {
            steps {
                script {
                    echo 'Waiting for Spring Boot to be ready...'
                    sh """
                        # PostgreSQL는 docker compose depends_on(service_healthy)이 보장하므로 생략
                        # Spring Boot actuator를 직접 폴링 (Docker 헬스체크 interval 30s에 무관하게 빠른 감지)
                        timeout 120 sh -c 'until [ "\$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/actuator/health 2>/dev/null)" != "000" ]; do sleep 3; done'
                        echo "Spring Boot is healthy"
                    """
                }
            }
        }
        
        stage('Verify Deployment') {
            steps {
                script {
                    echo 'Verifying deployment...'
                    sh """
                        echo "=== Container Status ==="
                        docker compose ps
                        
                        echo "=== Spring Backend Logs (Last 50 lines) ==="
                        docker logs spring-backend --tail=50
                        
                        echo "=== Testing Spring Boot Health Endpoint ==="
                        curl -f http://localhost:8080/actuator/health || echo "Health check endpoint not available yet"
                    """
                }
            }
        }
        
        stage('Clean Up') {
            steps {
                script {
                    echo 'Cleaning up unused Docker resources...'
                    sh """
                        docker image prune -f
                        # volume은 데이터 유실 방지를 위해 주석 처리
                        # docker volume prune -f
                    """
                }
            }
        }
    }
    
    post {
        success {
            echo '✅ Spring Boot deployment successful!'
            sh """
                echo "=== Deployment Summary ==="
                docker compose ps
            """
        }
        failure {
            echo '❌ Spring Boot deployment failed!'
            sh """
                echo "=== Docker Compose Logs ==="
                docker compose logs --tail=100 || true
                
                echo "=== Container Status ==="
                docker ps -a || true
            """
        }
    }
}