/**
 * Finora Free Gmail HTTPS Relay (Google Apps Script)
 *
 * Setup (2 minutes, 100% free, works on Render Free):
 * 1. Open https://script.google.com -> New project
 * 2. Paste this entire file and change SECRET below to any random password
 * 3. Click Deploy -> New deployment -> Select type: Web app
 *    - Execute as: Me (your Gmail)
 *    - Who has access: Anyone
 * 4. Click Deploy -> Authorize access (allow sending email) -> Copy the Web App URL
 * 5. Add two env vars in Render (finora-api -> Environment):
 *    - GOOGLE_MAIL_WEBHOOK_URL    = <copied Web App URL>
 *    - GOOGLE_MAIL_WEBHOOK_SECRET = <same SECRET string>
 */

const SECRET = 'CHANGE_ME_TO_A_RANDOM_SECRET';

function doPost(e) {
  try {
    const data = JSON.parse(e.postData.contents);

    if (SECRET && data.secret !== SECRET) {
      return jsonResponse({ ok: false, error: 'Unauthorized' });
    }
    if (!data.to || !data.subject) {
      return jsonResponse({ ok: false, error: 'Missing required fields: to, subject' });
    }

    MailApp.sendEmail({
      to: data.to,
      subject: data.subject,
      body: data.text || '',
      htmlBody: data.html || '',
      name: data.fromName || 'Finora',
    });

    return jsonResponse({ ok: true });
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  }
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
