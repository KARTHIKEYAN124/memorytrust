# 🚀 MemoryTrust Live Deployment Guide

**Deploy MemoryTrust to production on the internet with a live website**

---

## 🎯 Deployment Options

### Option 1: Railway.app (Recommended - Easiest)
- ✅ **Free tier** available ($5-10/month production)
- ✅ **1-click GitHub deployment**
- ✅ **Built-in PostgreSQL, Redis**
- ✅ **Custom domains**
- ✅ **HTTPS automatic**
- ⏱️ **Setup time: 5 minutes**

### Option 2: Render.com
- ✅ Free tier available
- ✅ GitHub integration
- ✅ PostgreSQL included
- ⏱️ Setup time: 10 minutes

### Option 3: AWS (Full Control)
- ✅ Production-grade
- ⚠️ Requires credit card
- ⏱️ Setup time: 30 minutes
- 📋 See `docs/deployment/production.md`

---

## 🚄 RAILWAY.APP DEPLOYMENT (Easiest - Do This First)

### Step 1: Create Railway Account

1. Go to https://railway.app
2. Click "Start Building"
3. Sign in with GitHub (recommended)
4. Authorize Railway to access your GitHub account

### Step 2: Create New Project

1. In Railway dashboard, click "+ New Project"
2. Select "Deploy from GitHub repo"
3. Find and select `KARTHIKEYAN124/memorytrust`
4. Click "Deploy"

### Step 3: Add Services

Railway will automatically detect and create:

1. **Frontend (Next.js)**
   - Automatically builds from `apps/web/`
   - Deploys to: `yourapp.up.railway.app`

2. **Backend (Spring Boot)**
   - Automatically builds from `services/memory-core/`
   - Port: 8080
   - Runs migrations automatically

3. **AI Engine (FastAPI)**
   - Builds from `services/ai-engine/`
   - Port: 8000

4. **PostgreSQL** (Auto-added)
   - Database automatically created
   - Variables set automatically

5. **Redis** (Auto-added)
   - Cache automatically configured

### Step 4: Configure Environment Variables

In Railway dashboard, go to each service and add:

**For memory-core (Spring Boot):**
```
DATABASE_URL=postgresql://...     (auto-set by Railway)
REDIS_URL=redis://...              (auto-set by Railway)
JWT_SECRET=your-secret-key-here
API_PORT=8080
ENVIRONMENT=production
```

**For ai-engine (FastAPI):**
```
DATABASE_URL=postgresql://...     (auto-set)
REDIS_URL=redis://...              (auto-set)
API_PORT=8000
ENVIRONMENT=production
```

**For web (Next.js):**
```
NEXT_PUBLIC_API_URL=https://your-backend.up.railway.app
NEXT_PUBLIC_ENVIRONMENT=production
```

### Step 5: Deploy

1. Click "Deploy" button
2. Watch the build progress
3. All services deploy automatically
4. Wait for health checks to pass

### Step 6: Access Your Live Site

After deployment:

```
Frontend:  https://memorytrust-web.up.railway.app
API Docs:  https://memorytrust-api.up.railway.app/swagger-ui.html
Grafana:   https://memorytrust-api.up.railway.app:3001
```

✅ **Your MemoryTrust is now LIVE on the internet!**

---

## 🌐 Set Up Custom Domain (Optional)

1. Register domain (Namecheap, GoDaddy, etc.)
2. In Railway project settings, go to "Networking"
3. Add custom domain: `memorytrust.yourdomainname.com`
4. Update DNS records as Railway instructs
5. HTTPS automatically configured via Let's Encrypt

---

## 📊 Verify Deployment

```bash
# Check if services are running
curl https://memorytrust-api.up.railway.app/actuator/health
curl https://memorytrust-web.up.railway.app/

# View logs
# In Railway dashboard, click on each service → "Logs"

# Access dashboard
open https://memorytrust-web.up.railway.app
# Login: demo@example.com / demo_password
```

---

## 🔄 Continuous Deployment (Auto)

Railway automatically deploys when you push to GitHub:

```bash
# Make changes locally
git add .
git commit -m "feat: your feature"
git push origin master

# Railway automatically:
# 1. Detects the change
# 2. Builds Docker image
# 3. Runs tests
# 4. Deploys to production
# 5. Runs migrations
# 6. Verifies health checks
```

---

## 🛠️ RENDER.COM DEPLOYMENT (Alternative)

### Step 1: Create Render Account

1. Go to https://render.com
2. Sign up with GitHub
3. Authorize access

### Step 2: Create Web Service

1. Click "New +"
2. Select "Web Service"
3. Connect your GitHub repo
4. Select `KARTHIKEYAN124/memorytrust`
5. Configure:
   - **Name:** memorytrust-api
   - **Environment:** Docker
   - **Region:** Choose closest to you
   - **Plan:** Free (or Starter)

### Step 3: Set Environment Variables

Add in Render dashboard:
```
DATABASE_URL=
REDIS_URL=
JWT_SECRET=your-secret
ENVIRONMENT=production
```

### Step 4: Deploy

Render automatically deploys from GitHub. Access at:
```
https://memorytrust-api.onrender.com
```

---

## 🌍 AWS DEPLOYMENT (Production-Grade)

### Prerequisites

1. AWS Account (requires credit card)
2. Terraform installed locally
3. AWS CLI configured

### Steps

```bash
# 1. Configure AWS credentials
aws configure
# Enter: Access Key, Secret Access Key, Region (eu-central-1)

# 2. Navigate to infrastructure
cd infrastructure/terraform

# 3. Initialize Terraform
terraform init

# 4. Review plan
terraform plan

# 5. Deploy
terraform apply

# 6. Wait for resources to be created (~15-20 minutes)

# 7. Get outputs
terraform output

# 8. Access your app
open $(terraform output -raw website_url)
```

### AWS Services Created

- 🗄️ RDS PostgreSQL (Multi-AZ)
- 💾 ElastiCache Redis
- 📱 ECS Fargate (containers)
- 🔗 Application Load Balancer
- 🌐 CloudFront CDN
- 🔐 ACM SSL Certificate
- 📊 CloudWatch monitoring

**Cost:** ~$50-100/month

---

## 🔐 Production Security Checklist

- [ ] Enable HTTPS (auto in Railway/Render)
- [ ] Set strong JWT_SECRET
- [ ] Configure database backups
- [ ] Enable CloudTrail/audit logging
- [ ] Set up monitoring/alerts
- [ ] Configure rate limiting
- [ ] Enable WAF
- [ ] Regular security scans

---

## 📊 Monitoring Live Site

### Railway Dashboard

```
https://railway.app/dashboard
```

Shows:
- ✅ Service status
- 📈 CPU/Memory usage
- 📋 Logs
- 🔄 Deployment history
- 💰 Usage costs

### Grafana (Built-in)

```
https://memorytrust-api.up.railway.app:3001
```

Login: admin/admin

Dashboards:
- Memory operations
- API latency
- Error rates
- Database connections

---

## 🚨 Troubleshooting

### Services won't start

```bash
# Check logs
# In Railway: Dashboard → Service → Logs

# Common issues:
# 1. Missing environment variables
# 2. Database not ready yet
# 3. Port already in use
# 4. Out of memory
```

### Database connection fails

```bash
# Check if PostgreSQL service is running
# In Railway: Dashboard → Services

# Verify DATABASE_URL format:
# postgresql://user:password@host:5432/dbname
```

### High latency

```bash
# Check if services are replicas
# In Railway: Service → Settings → Replicas

# Increase from 1 to 2-3 replicas
```

---

## 💰 Estimated Costs

| Service | Railway | Render | AWS |
|---------|---------|--------|-----|
| **Frontend** | $5 | Free | $20 |
| **API** | $5-10 | Free | $30 |
| **Database** | $5-15 | Free | $40-50 |
| **Cache** | $5 | Free | $15-20 |
| **Total/Month** | **$20-30** | **Free** | **$100-140** |

**Recommendation:** Start with Railway ($20-30/month) for production quality. Use Render if free tier OK.

---

## 📈 Scaling Up

### Add more replicas

Railway:
```
Service → Settings → Replicas → Set to 3-5
```

### Increase database size

Railway:
```
PostgreSQL → Settings → Upgrade Plan
```

### Add load balancing

Automatic in Railway/Render/AWS

### Add CDN caching

Automatic in AWS; consider Cloudflare for Railway

---

## 🔄 Zero-Downtime Deployments

MemoryTrust is configured for:

✅ **Rolling deployments** (new instance before killing old)
✅ **Health checks** (waits for service ready)
✅ **Database migrations** (auto-run before deploy)
✅ **Cache invalidation** (automatic)

Deploy with zero downtime:

```bash
git push origin master
# Railway auto-deploys while keeping service online
```

---

## 📞 Getting Help

| Issue | Resource |
|-------|----------|
| Railway help | https://docs.railway.app |
| Render help | https://render.com/docs |
| AWS help | https://docs.aws.amazon.com |
| Docker help | https://docs.docker.com |
| GitHub help | https://docs.github.com |

---

## ✅ Your Site is Live!

After deployment:

```
🌐 Website:     https://memorytrust-web.up.railway.app
📱 API:         https://memorytrust-api.up.railway.app
📊 Grafana:     https://memorytrust-api.up.railway.app:3001
📖 API Docs:    https://memorytrust-api.up.railway.app/swagger-ui.html
🔍 Dashboard:   https://memorytrust-web.up.railway.app/dashboard

Login:
  Email: demo@example.com
  Password: demo_password
```

---

## 🎉 Summary

| Step | Time | Status |
|------|------|--------|
| 1. Create Railway account | 2 min | ⏱️ |
| 2. Connect GitHub repo | 1 min | ⏱️ |
| 3. Add services | 2 min | ⏱️ |
| 4. Set environment vars | 3 min | ⏱️ |
| 5. Deploy | 5-10 min | ⏱️ |
| 6. Verify running | 2 min | ⏱️ |
| **Total** | **15 min** | **✅** |

**Your MemoryTrust is LIVE on the internet!** 🚀

---

**Next:** Add custom domain, enable monitoring, run experiments

---

## 📚 Additional Resources

- `docs/deployment/local-setup.md` — Local development
- `docs/deployment/production.md` — Production details
- `SECURITY.md` — Security configuration
- `MONITORING.md` — Monitoring setup

---

**🎉 MemoryTrust is now LIVE & ACCESSIBLE ON THE INTERNET!**
