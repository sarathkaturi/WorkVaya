import { NestFactory } from '@nestjs/core';
import { ValidationPipe } from '@nestjs/common';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import type { NextFunction, Request, Response } from 'express';
import { AppModule } from './app.module';

async function bootstrap() {
  const app = await NestFactory.create(AppModule, {
    logger: ['error', 'warn', 'log'],
  });

  // Respect reverse proxy headers (HTTPS / client IP) when deployed behind Nginx, Caddy, or ALB.
  const expressApp = app.getHttpAdapter().getInstance();
  expressApp.set('trust proxy', Number(process.env.TRUST_PROXY || 1));

  // Security headers + structured JSON request logging (never logs Authorization headers or bodies).
  app.use((req: Request, res: Response, next: NextFunction) => {
    const start = Date.now();
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('X-Frame-Options', 'DENY');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.on('finish', () => {
      const entry = {
        level: res.statusCode >= 500 ? 'error' : res.statusCode >= 400 ? 'warn' : 'info',
        ts: new Date().toISOString(),
        method: req.method,
        path: req.originalUrl?.split('?')[0] || req.path,
        status: res.statusCode,
        durationMs: Date.now() - start,
      };
      console.log(JSON.stringify(entry));
    });
    next();
  });

  // Explicit CORS allowlist — never wildcard '*' on authenticated APIs.
  const allowedOrigins = (process.env.ALLOWED_CORS_ORIGINS || 'http://localhost:3000')
    .split(',')
    .map((o) => o.trim())
    .filter(Boolean);
  app.enableCors({
    origin: (origin, cb) => {
      if (!origin || allowedOrigins.includes(origin)) return cb(null, true);
      return cb(new Error('CORS origin not allowed'), false);
    },
    credentials: true,
    methods: ['GET', 'POST', 'PATCH', 'PUT', 'DELETE', 'OPTIONS'],
    allowedHeaders: ['Content-Type', 'Authorization', 'Idempotency-Key'],
  });

  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(new ValidationPipe({ whitelist: true, forbidNonWhitelisted: true, transform: true }));
  app.enableShutdownHooks();

  if (process.env.NODE_ENV !== 'production') {
    const swaggerConfig = new DocumentBuilder()
      .setTitle('WORKVAYA Central API')
      .setDescription('Unified /api/v1/ backend for Android, Web, iOS, and Platform Staff')
      .setVersion('1.0.0')
      .addBearerAuth()
      .build();
    const document = SwaggerModule.createDocument(app, swaggerConfig);
    SwaggerModule.setup('api/v1/docs', app, document);
  }

  const port = Number(process.env.PORT || 3000);
  await app.listen(port, '0.0.0.0');
  console.log(JSON.stringify({ level: 'info', msg: 'WORKVAYA API started', port, env: process.env.NODE_ENV || 'development' }));
}
bootstrap();
