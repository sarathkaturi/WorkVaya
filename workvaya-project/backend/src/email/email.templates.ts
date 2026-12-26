import { escapeHtml } from '../common/auth-session.util';

export interface RenderedEmail {
  subject: string;
  text: string;
  html: string;
}

function wrapWorkvayaHtml(title: string, bodyHtml: string): string {
  const safeTitle = escapeHtml(title);
  return `<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8" /><title>${safeTitle}</title></head>
<body style="margin:0;padding:24px;background:#F5F3F5;font-family:Arial,sans-serif;color:#32132F;">
  <div style="max-width:560px;margin:0 auto;background:#FFFFFF;border-radius:16px;overflow:hidden;border:1px solid #E5DDE4;">
    <div style="background:#C8103D;color:#FFFFFF;padding:18px 24px;">
      <strong style="font-size:18px;letter-spacing:0.6px;">WORKVAYA</strong>
    </div>
    <div style="padding:24px;line-height:1.5;font-size:14px;">
      <h2 style="margin:0 0 12px 0;color:#35132F;font-size:18px;">${safeTitle}</h2>
      ${bodyHtml}
      <hr style="border:none;border-top:1px solid #EFEAEF;margin:24px 0 14px 0;" />
      <p style="margin:0;font-size:12px;color:#6E5A6C;">
        WORKVAYA never asks for or sends your existing password. If you did not request this, please ignore this email or contact support.
      </p>
    </div>
  </div>
</body>
</html>`;
}

export function renderEmailVerificationTemplate(name: string, otpCode: string, ttlMinutes: number): RenderedEmail {
  const safeName = escapeHtml(name || 'there');
  const safeOtp = escapeHtml(otpCode);
  return {
    subject: 'Verify your WORKVAYA email address',
    text: `Hi ${name || 'there'}, your WORKVAYA email verification code is ${otpCode}. It expires in ${ttlMinutes} minutes.`,
    html: wrapWorkvayaHtml(
      'Verify your email address',
      `<p>Hi ${safeName},</p><p>Use this one-time code to verify your email address:</p><p style="font-size:26px;font-weight:bold;letter-spacing:6px;color:#C8103D;">${safeOtp}</p><p>This code expires in ${ttlMinutes} minutes and can be used once.</p>`,
    ),
  };
}

export function renderPasswordResetLinkTemplate(name: string, resetUrl: string, ttlMinutes: number): RenderedEmail {
  const safeName = escapeHtml(name || 'there');
  const safeUrl = escapeHtml(resetUrl);
  return {
    subject: 'Reset your WORKVAYA password',
    text: `Hi ${name || 'there'}, reset your WORKVAYA password using this single-use link (expires in ${ttlMinutes} minutes): ${resetUrl}\nWe never email your existing password.`,
    html: wrapWorkvayaHtml(
      'Reset your password',
      `<p>Hi ${safeName},</p><p>We received a request to reset your password. Use the button below to choose a new password:</p><p><a href="${safeUrl}" style="display:inline-block;background:#C8103D;color:#FFFFFF;text-decoration:none;padding:12px 22px;border-radius:999px;font-weight:bold;">Set New Password</a></p><p style="font-size:12px;color:#6E5A6C;">This link expires in ${ttlMinutes} minutes and is invalidated as soon as you use it or request a new reset.</p>`,
    ),
  };
}

export function renderPasswordResetOtpTemplate(name: string, otpCode: string, ttlMinutes: number): RenderedEmail {
  const safeName = escapeHtml(name || 'there');
  const safeOtp = escapeHtml(otpCode);
  return {
    subject: 'Your WORKVAYA password reset code',
    text: `Hi ${name || 'there'}, your WORKVAYA password reset OTP is ${otpCode}. It expires in ${ttlMinutes} minutes. We never send your existing password.`,
    html: wrapWorkvayaHtml(
      'Password reset verification code',
      `<p>Hi ${safeName},</p><p>Enter this one-time code to reset your password:</p><p style="font-size:26px;font-weight:bold;letter-spacing:6px;color:#C8103D;">${safeOtp}</p><p>Expires in ${ttlMinutes} minutes. Older reset codes and links have been invalidated.</p>`,
    ),
  };
}

export function renderPasswordChangedAlertTemplate(name: string, timestampIso: string): RenderedEmail {
  const safeName = escapeHtml(name || 'there');
  const safeTime = escapeHtml(timestampIso);
  return {
    subject: 'Security alert: Your WORKVAYA password was changed',
    text: `Hi ${name || 'there'}, your WORKVAYA password was changed on ${timestampIso}. All existing signed-in sessions were signed out for your protection.`,
    html: wrapWorkvayaHtml(
      'Your password was changed',
      `<p>Hi ${safeName},</p><p>Your account password was changed on <strong>${safeTime}</strong>.</p><p>All previously active sessions have been signed out automatically. If this was not you, reset your password immediately and contact WORKVAYA support.</p>`,
    ),
  };
}

export function renderOrderEventTemplate(
  title: string,
  body: string,
  orderRef?: string,
): RenderedEmail {
  const safeBody = escapeHtml(body);
  const refBlock = orderRef
    ? `<p style="font-size:12px;color:#6E5A6C;">Reference: <strong>${escapeHtml(orderRef)}</strong></p>`
    : '';
  return {
    subject: orderRef ? `${title} (${orderRef})` : title,
    text: orderRef ? `${title} — ${body} [Ref: ${orderRef}]` : `${title} — ${body}`,
    html: wrapWorkvayaHtml(title, `<p>${safeBody}</p>${refBlock}`),
  };
}
