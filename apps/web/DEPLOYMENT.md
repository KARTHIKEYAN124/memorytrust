# Deployment Guide

## Prerequisites

- Docker and Docker Compose
- Node.js 20+
- npm or yarn
- Git
- Access to production environment

## Development Deployment

### Local Development

```bash
# Navigate to web directory
cd apps/web

# Install dependencies
npm install

# Configure environment
cp .env.example .env.local
# Edit .env.local with local API URL

# Start development server
npm run dev

# Access at http://localhost:3000
```

## Production Deployment

### 1. Environment Setup

Create production environment file:

```bash
cat > .env.production.local << EOF
NEXT_PUBLIC_API_URL=https://api.memorytrust.com
NEXT_PUBLIC_API_TIMEOUT=30000
NEXT_PUBLIC_AUTH_ENABLED=true
NEXT_PUBLIC_JWT_STORAGE_KEY=memorytrust_token
NEXT_PUBLIC_ENABLE_MEMORY_GRAPH=true
NEXT_PUBLIC_ENABLE_REAL_TIME=true
NEXT_PUBLIC_ENABLE_ANALYTICS=true
NEXT_PUBLIC_THEME=light
NEXT_PUBLIC_PAGINATION_SIZE=20
NEXT_PUBLIC_MAX_UPLOAD_SIZE=104857600
NEXT_PUBLIC_ENABLE_TELEMETRY=true
NEXT_PUBLIC_ENVIRONMENT=production
NEXT_PUBLIC_SSE_ENABLED=true
NEXT_PUBLIC_SSE_ENDPOINT=/api/v1/events
NEXT_PUBLIC_FRONTEND_URL=https://memorytrust.com
EOF
```

### 2. Build Optimization

```bash
# Build optimized bundle
npm run build

# Analyze bundle size
npm run build
# Check .next/static for size breakdown

# Check production ready
npm run type-check
npm run lint
```

### 3. Docker Build

#### Option A: Single Stage (Development)

```bash
# Build image
docker build -t memorytrust-web:latest .

# Test locally
docker run -p 3000:3000 \
  -e NEXT_PUBLIC_API_URL=http://localhost:8080 \
  memorytrust-web:latest
```

#### Option B: Multi-Stage (Production)

```bash
# Build with optimizations
docker build \
  --build-arg NODE_ENV=production \
  -t memorytrust-web:1.0.0 .

# Tag for registry
docker tag memorytrust-web:1.0.0 registry.example.com/memorytrust-web:1.0.0
docker tag memorytrust-web:1.0.0 registry.example.com/memorytrust-web:latest

# Push to registry
docker push registry.example.com/memorytrust-web:1.0.0
docker push registry.example.com/memorytrust-web:latest
```

### 4. Container Registry

#### Docker Hub

```bash
docker tag memorytrust-web:latest username/memorytrust-web:latest
docker push username/memorytrust-web:latest
```

#### AWS ECR

```bash
# Configure AWS credentials
aws configure

# Create repository
aws ecr create-repository --repository-name memorytrust-web

# Login to ECR
aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin 123456789.dkr.ecr.us-east-1.amazonaws.com

# Build and push
docker build -t 123456789.dkr.ecr.us-east-1.amazonaws.com/memorytrust-web:latest .
docker push 123456789.dkr.ecr.us-east-1.amazonaws.com/memorytrust-web:latest
```

#### Azure ACR

```bash
# Login to ACR
az acr login --name myregistry

# Build and push
docker build -t myregistry.azurecr.io/memorytrust-web:latest .
docker push myregistry.azurecr.io/memorytrust-web:latest
```

### 5. Docker Compose Deployment

Create `docker-compose.prod.yml`:

```yaml
version: '3.8'

services:
  web:
    image: memorytrust-web:1.0.0
    container_name: memorytrust-web
    ports:
      - "3000:3000"
    environment:
      NEXT_PUBLIC_API_URL: https://api.memorytrust.com
      NEXT_PUBLIC_JWT_STORAGE_KEY: memorytrust_token
      NODE_ENV: production
    restart: always
    healthcheck:
      test: ["CMD", "wget", "--quiet", "--tries=1", "--spider", "http://localhost:3000"]
      interval: 30s
      timeout: 10s
      retries: 3
      start_period: 40s
    networks:
      - memorytrust
    labels:
      - "com.memorytrust.app=web"
      - "com.memorytrust.version=1.0.0"

networks:
  memorytrust:
    driver: bridge
```

Deploy with Docker Compose:

```bash
# Start services
docker-compose -f docker-compose.prod.yml up -d

# View logs
docker-compose -f docker-compose.prod.yml logs -f web

# Stop services
docker-compose -f docker-compose.prod.yml down
```

### 6. Kubernetes Deployment

Create `k8s-deployment.yaml`:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: memorytrust-web
  namespace: memorytrust
spec:
  replicas: 3
  selector:
    matchLabels:
      app: memorytrust-web
  template:
    metadata:
      labels:
        app: memorytrust-web
    spec:
      containers:
        - name: web
          image: registry.example.com/memorytrust-web:1.0.0
          imagePullPolicy: IfNotPresent
          ports:
            - containerPort: 3000
          env:
            - name: NEXT_PUBLIC_API_URL
              valueFrom:
                configMapKeyRef:
                  name: memorytrust-config
                  key: api-url
            - name: NODE_ENV
              value: "production"
          resources:
            requests:
              memory: "256Mi"
              cpu: "250m"
            limits:
              memory: "512Mi"
              cpu: "500m"
          livenessProbe:
            httpGet:
              path: /
              port: 3000
            initialDelaySeconds: 30
            periodSeconds: 10
            timeoutSeconds: 5
            failureThreshold: 3
          readinessProbe:
            httpGet:
              path: /
              port: 3000
            initialDelaySeconds: 10
            periodSeconds: 5
            timeoutSeconds: 3
            failureThreshold: 2
---
apiVersion: v1
kind: Service
metadata:
  name: memorytrust-web
  namespace: memorytrust
spec:
  type: LoadBalancer
  ports:
    - port: 80
      targetPort: 3000
      protocol: TCP
  selector:
    app: memorytrust-web
---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: memorytrust-web-hpa
  namespace: memorytrust
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: memorytrust-web
  minReplicas: 2
  maxReplicas: 10
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
    - type: Resource
      resource:
        name: memory
        target:
          type: Utilization
          averageUtilization: 80
```

Deploy to Kubernetes:

```bash
# Create namespace
kubectl create namespace memorytrust

# Create ConfigMap
kubectl create configmap memorytrust-config \
  --from-literal=api-url=https://api.memorytrust.com \
  -n memorytrust

# Deploy
kubectl apply -f k8s-deployment.yaml

# Check status
kubectl get deployment -n memorytrust
kubectl get pods -n memorytrust
kubectl get svc -n memorytrust
```

### 7. CDN and Caching

For AWS CloudFront:

```bash
# Create CloudFront distribution pointing to ALB/ELB
aws cloudfront create-distribution --distribution-config file://cloudfront-config.json
```

Configure caching headers in `next.config.js`:

```javascript
headers: async () => {
  return [
    {
      source: '/_next/static/:path*',
      headers: [
        {
          key: 'Cache-Control',
          value: 'public, max-age=31536000, immutable',
        },
      ],
    },
    {
      source: '/static/:path*',
      headers: [
        {
          key: 'Cache-Control',
          value: 'public, max-age=31536000',
        },
      ],
    },
    {
      source: '/:path*',
      headers: [
        {
          key: 'Cache-Control',
          value: 'public, max-age=0, must-revalidate',
        },
      ],
    },
  ];
},
```

### 8. SSL/TLS Configuration

#### Nginx Reverse Proxy

```nginx
upstream nextjs {
  server memorytrust-web:3000;
}

server {
  listen 443 ssl http2;
  server_name memorytrust.com;

  ssl_certificate /etc/letsencrypt/live/memorytrust.com/fullchain.pem;
  ssl_certificate_key /etc/letsencrypt/live/memorytrust.com/privkey.pem;
  
  ssl_protocols TLSv1.2 TLSv1.3;
  ssl_ciphers HIGH:!aNULL:!MD5;
  ssl_prefer_server_ciphers on;

  client_max_body_size 100M;

  gzip on;
  gzip_types text/plain text/css application/json application/javascript;

  location / {
    proxy_pass http://nextjs;
    proxy_http_version 1.1;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection 'upgrade';
    proxy_set_header Host $host;
    proxy_cache_bypass $http_upgrade;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
  }
}

server {
  listen 80;
  server_name memorytrust.com;
  return 301 https://$server_name$request_uri;
}
```

### 9. Monitoring and Logging

#### ELK Stack Configuration

```bash
# Create log aggregation with Elasticsearch, Logstash, Kibana
docker-compose -f monitoring-compose.yml up -d

# Configure Next.js logging
# See: https://nextjs.org/docs/advanced-features/logging
```

#### Application Insights (Azure)

```javascript
// Add to app layout
import { ApplicationInsights } from '@microsoft/applicationinsights-web';

const appInsights = new ApplicationInsights({
  config: {
    instrumentationKey: process.env.NEXT_PUBLIC_APPINSIGHTS_KEY,
  },
});
```

### 10. Performance Optimization

Pre-deployment checklist:

- [ ] Run production build: `npm run build`
- [ ] Check bundle size is <500KB
- [ ] Verify all images are optimized
- [ ] Enable gzip compression
- [ ] Set up CDN for static assets
- [ ] Configure caching headers
- [ ] Enable BROTLI compression
- [ ] Test Web Vitals performance
- [ ] Run accessibility audit

```bash
npm run build
npm run analyze  # If analyzing plugin installed
```

### 11. Rollback Procedure

```bash
# Keep previous version available
docker tag memorytrust-web:1.0.0 memorytrust-web:1.0.0-backup

# If needed, rollback
docker-compose -f docker-compose.prod.yml down
docker-compose -f docker-compose.prod.yml up -d  # Uses previous version

# Or with Kubernetes
kubectl rollout history deployment/memorytrust-web -n memorytrust
kubectl rollout undo deployment/memorytrust-web -n memorytrust
```

### 12. Health Checks

```bash
# Check application is healthy
curl https://memorytrust.com/

# Check specific health endpoint
curl https://memorytrust.com/api/health

# Monitor logs
docker logs -f memorytrust-web

# Check container stats
docker stats memorytrust-web
```

## Maintenance

### Updates

```bash
# Pull latest code
git pull origin main

# Install dependencies
npm install

# Build new version
npm run build

# Tag and push
docker build -t memorytrust-web:1.1.0 .
docker tag memorytrust-web:1.1.0 registry.example.com/memorytrust-web:1.1.0
docker push registry.example.com/memorytrust-web:1.1.0

# Deploy
docker-compose -f docker-compose.prod.yml down
# Update docker-compose.prod.yml with new image tag
docker-compose -f docker-compose.prod.yml up -d
```

### Cleanup

```bash
# Remove old images
docker image prune -a --filter "until=720h"

# Remove unused volumes
docker volume prune

# Clean Next.js cache
rm -rf .next
```

## Troubleshooting

### High Memory Usage
- Check for memory leaks in React components
- Increase container memory limits
- Analyze bundle with webpack-bundle-analyzer

### Slow Page Load
- Enable gzip/brotli compression
- Configure CDN caching
- Optimize images
- Check API response times

### High CPU Usage
- Scale horizontally with more replicas
- Check for infinite loops in components
- Profile with Chrome DevTools

### Connection Issues
- Verify firewall rules
- Check API endpoint accessibility
- Validate SSL certificate
- Check DNS resolution

For more information, see the main README.md and architectural documentation.
