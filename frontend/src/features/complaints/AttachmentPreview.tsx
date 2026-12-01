import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import * as complaintsApi from './complaintsApi';

type Attachment = complaintsApi.ComplaintDetail['attachments'][number];

/** Files need the bearer token, so an image is fetched and shown from an object URL. */
export default function AttachmentPreview({ file }: { file: Attachment }) {
  const { t } = useTranslation();
  const [url, setUrl] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);
  const isImage = file.contentType.startsWith('image/');

  useEffect(() => {
    if (!isImage) return;
    let objectUrl: string | null = null;
    let active = true;
    complaintsApi
      .attachmentBlob(file.id)
      .then((blob) => {
        if (!active) return;
        objectUrl = URL.createObjectURL(new Blob([blob], { type: file.contentType }));
        setUrl(objectUrl);
      })
      .catch(() => active && setFailed(true));
    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [file.id, file.contentType, isImage]);

  return (
    <figure style={{ margin: 0 }}>
      {url && (
        <img
          src={url}
          alt={t('fix.photoAlt')}
          style={{ maxWidth: 260, maxHeight: 200, borderRadius: 8, display: 'block' }}
        />
      )}
      {failed && <p role="alert">{t('common.downloadError')}</p>}
      <button
        type="button"
        onClick={() => {
          setFailed(false);
          complaintsApi.downloadAttachment(file.id, file.fileName).catch(() => setFailed(true));
        }}
      >
        {t('fix.download')} {file.fileName}
      </button>
    </figure>
  );
}
